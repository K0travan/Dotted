package com.minimal.dotted;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.location.GnssStatus;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;

import com.minimal.dotted.view.PrivacyDotView;
import com.minimal.dotted.view.SpringEase;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Draws a single iOS-style privacy dot at the top of the screen whenever the
 * camera, microphone, screen recording or GPS is in use.
 *
 * Detection is entirely local:
 *  - Camera: CameraManager availability callbacks
 *  - Microphone: AudioManager active recording configurations
 *  - Screen recording / casting: DisplayManager display state
 *  - Location: GnssStatus callbacks (requires location permission)
 */
public class DottedService extends AccessibilityService {
    public static volatile boolean isRunning = false;

    public static final String ACTION_PREVIEW = "com.minimal.dotted.PREVIEW_DOT";
    public static final String EXTRA_PREVIEW_STATE = "preview_state";
    public static final long PREVIEW_DURATION_MS = 3000L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> activeCameras = new HashSet<>();
    private final Runnable previewTimeout = () -> {
        previewState = PrivacyDotView.STATE_OFF;
        updateDot();
    };

    private WindowManager windowManager;
    private FrameLayout overlay;
    private WindowManager.LayoutParams overlayParams;
    private PrivacyDotView dotView;
    private boolean overlayAttached = false;

    private Prefs prefs;
    private int lastOffsetX = Prefs.DEFAULT_OFFSET_X;
    private int lastOffsetY = Prefs.DEFAULT_OFFSET_Y;

    private CameraManager cameraManager;
    private AudioManager audioManager;
    private DisplayManager displayManager;
    private LocationManager locationManager;

    private CameraManager.AvailabilityCallback cameraCallback;
    private AudioManager.AudioRecordingCallback audioCallback;
    private DisplayManager.DisplayListener displayListener;
    private GnssStatus.Callback gnssCallback;

    private BroadcastReceiver settingsReceiver;
    private boolean tornDown = false;

    private boolean micActive = false;
    private boolean screenRecording = false;
    private boolean gnssActive = false;
    private int previewState = PrivacyDotView.STATE_OFF;
    private int dotState = PrivacyDotView.STATE_OFF;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        isRunning = true;
        tornDown = false;
        prefs = Prefs.load(this);
        lastOffsetX = prefs.offsetX;
        lastOffsetY = prefs.offsetY;

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        displayManager = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        registerSettingsReceiver();
        createOverlay();
        applyAppearanceToDot();
        registerSensors();
        readInitialStates();
        updateDot();
    }

    private void registerSettingsReceiver() {
        if (settingsReceiver != null) return;
        settingsReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent != null ? intent.getAction() : null;
                if (ACTION_PREVIEW.equals(action)) {
                    showPreview(intent.getIntExtra(EXTRA_PREVIEW_STATE, PrivacyDotView.STATE_OFF));
                } else {
                    onSettingsChanged();
                }
            }
        };
        IntentFilter filter = new IntentFilter(Prefs.ACTION_SETTINGS_CHANGED);
        filter.addAction(ACTION_PREVIEW);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(settingsReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(settingsReceiver, filter);
        }
    }

    private void onSettingsChanged() {
        prefs = Prefs.load(DottedService.this);
        ensureGnssCallback();
        applyAppearanceToDot();

        boolean moved = prefs.offsetX != lastOffsetX || prefs.offsetY != lastOffsetY;
        lastOffsetX = prefs.offsetX;
        lastOffsetY = prefs.offsetY;
        if (moved) positionOverlay();

        updateDot();
    }

    private void applyAppearanceToDot() {
        if (dotView == null || prefs == null) return;
        dotView.setDotRadiusDp(prefs.dotSizeDp / 2f);
        for (int i = 0; i < 4; i++) {
            int state = i + 1; // MIC..LOC
            dotView.setStateColor(state, Prefs.resolvedColor(prefs.baseColors, prefs.tints, i));
        }
    }

    private void registerSensors() {
        if (cameraManager != null && cameraCallback == null) {
            try {
                cameraCallback = new CameraManager.AvailabilityCallback() {
                    @Override
                    public void onCameraUnavailable(String cameraId) {
                        mainHandler.post(() -> {
                            activeCameras.add(cameraId);
                            updateDot();
                        });
                    }

                    @Override
                    public void onCameraAvailable(String cameraId) {
                        mainHandler.post(() -> {
                            activeCameras.remove(cameraId);
                            updateDot();
                        });
                    }
                };
                cameraManager.registerAvailabilityCallback(cameraCallback, mainHandler);
            } catch (Exception ignored) {
            }
        }

        if (audioManager != null && audioCallback == null) {
            try {
                audioCallback = new AudioManager.AudioRecordingCallback() {
                    @Override
                    public void onRecordingConfigChanged(List<AudioRecordingConfiguration> configs) {
                        boolean active = configs != null && !configs.isEmpty();
                        mainHandler.post(() -> {
                            micActive = active;
                            updateDot();
                        });
                    }
                };
                audioManager.registerAudioRecordingCallback(audioCallback, mainHandler);
            } catch (Exception ignored) {
            }
        }

        if (displayManager != null && displayListener == null) {
            try {
                displayListener = new DisplayManager.DisplayListener() {
                    @Override
                    public void onDisplayAdded(int displayId) {
                        screenRecording = readScreenRecordingActive();
                        updateDot();
                    }

                    @Override
                    public void onDisplayRemoved(int displayId) {
                        screenRecording = readScreenRecordingActive();
                        updateDot();
                    }

                    @Override
                    public void onDisplayChanged(int displayId) {
                        boolean active = readScreenRecordingActive();
                        if (active != screenRecording) {
                            screenRecording = active;
                            updateDot();
                        }
                    }
                };
                displayManager.registerDisplayListener(displayListener, mainHandler);
            } catch (Exception ignored) {
            }
        }

        ensureGnssCallback();
    }

    private void ensureGnssCallback() {
        if (gnssCallback != null || locationManager == null) return;
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            gnssCallback = new GnssStatus.Callback() {
                @Override
                public void onStarted() {
                    mainHandler.post(() -> {
                        gnssActive = true;
                        updateDot();
                    });
                }

                @Override
                public void onStopped() {
                    mainHandler.post(() -> {
                        gnssActive = false;
                        updateDot();
                    });
                }
            };
            locationManager.registerGnssStatusCallback(gnssCallback, mainHandler);
        } catch (Exception ignored) {
            gnssCallback = null;
        }
    }

    private void readInitialStates() {
        if (audioManager != null) {
            try {
                List<AudioRecordingConfiguration> recs =
                        audioManager.getActiveRecordingConfigurations();
                micActive = recs != null && !recs.isEmpty();
            } catch (Exception ignored) {
            }
        }
        screenRecording = readScreenRecordingActive();
    }

    private boolean readScreenRecordingActive() {
        if (displayManager == null) return false;
        try {
            Display[] displays = displayManager.getDisplays();
            for (Display d : displays) {
                if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
                int flags = d.getFlags();
                String name = d.getName() != null ? d.getName().toLowerCase(Locale.ROOT) : "";
                if (name.contains("record") || name.contains("screen") || name.contains("cast")
                        || (flags & Display.FLAG_PRESENTATION) != 0) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void showPreview(int state) {
        if (state < PrivacyDotView.STATE_MIC || state > PrivacyDotView.STATE_LOC) return;
        previewState = state;
        mainHandler.removeCallbacks(previewTimeout);
        mainHandler.postDelayed(previewTimeout, PREVIEW_DURATION_MS);
        updateDot();
    }

    private int computeState() {
        if (previewState != PrivacyDotView.STATE_OFF) return previewState;
        if (!prefs.enabled) return PrivacyDotView.STATE_OFF;
        if (!activeCameras.isEmpty()) return PrivacyDotView.STATE_CAM;
        if (micActive) return PrivacyDotView.STATE_MIC;
        if (screenRecording) return PrivacyDotView.STATE_REC;
        if (gnssActive) return PrivacyDotView.STATE_LOC;
        return PrivacyDotView.STATE_OFF;
    }

    /** Smooth spring-in / soft fade-out transitions for the dot. */
    private void updateDot() {
        int next = computeState();
        if (next == dotState) return;
        dotState = next;
        if (dotView == null) return;

        dotView.setPrivacyState(next);

        if (next != PrivacyDotView.STATE_OFF) {
            dotView.animate().cancel();
            if (dotView.getVisibility() != View.VISIBLE) {
                dotView.setVisibility(View.VISIBLE);
                dotView.setAlpha(0f);
                dotView.setScaleX(0.6f);
                dotView.setScaleY(0.6f);
            }
            // Glide in from hidden / mid-fade-out; if already visible only ensure full size.
            dotView.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(460)
                    .setInterpolator(SpringEase.SPRING)
                    .start();
        } else if (dotView.getVisibility() == View.VISIBLE) {
            dotView.animate().cancel();
            dotView.animate()
                    .alpha(0f)
                    .scaleX(0.6f)
                    .scaleY(0.6f)
                    .setDuration(280)
                    .setInterpolator(SpringEase.SMOOTH)
                    .withEndAction(() -> {
                        if (dotState == PrivacyDotView.STATE_OFF && dotView != null) {
                            dotView.setVisibility(View.GONE);
                        }
                    })
                    .start();
        }
    }

    private void createOverlay() {
        if (overlay != null || windowManager == null) return;

        overlay = new FrameLayout(this);
        overlay.setClipChildren(false);
        overlay.setClipToPadding(false);

        dotView = new PrivacyDotView(this);
        dotView.setVisibility(View.GONE);
        overlay.addView(dotView, new FrameLayout.LayoutParams(dp(24), dp(24)));

        overlayParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                Math.max(dp(26), statusBarHeightPx()),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        overlayParams.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        overlayParams.setTitle("Dotted");

        positionOverlay();
        try {
            windowManager.addView(overlay, overlayParams);
            overlayAttached = true;
        } catch (Exception ignored) {
        }
    }

    private void positionOverlay() {
        if (overlay == null || overlayParams == null || dotView == null || prefs == null) return;

        float density = getResources().getDisplayMetrics().density;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int box = dp(24);
        int barH = Math.max(dp(26), statusBarHeightPx());
        Rect cutout = readCutoutBounds();

        int baseHeight = barH;
        int baseLeft;
        int baseCenterY;
        if (cutout != null) {
            baseLeft = cutout.right + dp(3);
            baseCenterY = (cutout.top + cutout.bottom) / 2;
            baseHeight = Math.max(baseHeight, cutout.bottom + dp(6));
        } else {
            baseLeft = screenW - dp(46) - box;
            baseCenterY = barH / 2;
        }

        int offsetXPx = Math.round(prefs.offsetX * density);
        int offsetYPx = Math.round(prefs.offsetY * density);
        int windowH = baseHeight + Math.max(0, offsetYPx) + dp(8);

        int left = baseLeft + offsetXPx;
        int top = baseCenterY - box / 2 + offsetYPx;
        left = Math.max(0, Math.min(screenW - box, left));
        top = Math.max(0, Math.min(windowH - box, top));

        overlayParams.height = windowH;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dotView.getLayoutParams();
        lp.width = box;
        lp.height = box;
        lp.leftMargin = left;
        lp.topMargin = top;
        dotView.setLayoutParams(lp);

        if (overlayAttached) {
            try {
                windowManager.updateViewLayout(overlay, overlayParams);
            } catch (Exception ignored) {
            }
        }
    }

    private Rect readCutoutBounds() {
        if (Build.VERSION.SDK_INT < 29 || displayManager == null) return null;
        try {
            Display display = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
            if (display == null) return null;
            DisplayCutout cutout = display.getCutout();
            if (cutout == null) return null;
            Rect best = null;
            for (Rect r : cutout.getBoundingRects()) {
                if (r == null || r.isEmpty()) continue;
                if (best == null || r.right > best.right) best = r;
            }
            return best;
        } catch (Exception ignored) {
            return null;
        }
    }

    private int statusBarHeightPx() {
        try {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) return getResources().getDimensionPixelSize(id);
        } catch (Exception ignored) {
        }
        return dp(28);
    }

    private int dp(float v) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(v * density);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        mainHandler.post(this::positionOverlay);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Dotted does not read accessibility events or screen content.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        teardown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        teardown();
        super.onDestroy();
    }

    private void teardown() {
        if (tornDown) return;
        tornDown = true;
        isRunning = false;
        overlayAttached = false;
        previewState = PrivacyDotView.STATE_OFF;
        mainHandler.removeCallbacksAndMessages(null);

        try {
            if (cameraCallback != null && cameraManager != null) {
                cameraManager.unregisterAvailabilityCallback(cameraCallback);
            }
        } catch (Exception ignored) {
        }
        cameraCallback = null;

        try {
            if (audioCallback != null && audioManager != null) {
                audioManager.unregisterAudioRecordingCallback(audioCallback);
            }
        } catch (Exception ignored) {
        }
        audioCallback = null;

        try {
            if (displayListener != null && displayManager != null) {
                displayManager.unregisterDisplayListener(displayListener);
            }
        } catch (Exception ignored) {
        }
        displayListener = null;

        try {
            if (gnssCallback != null && locationManager != null) {
                locationManager.unregisterGnssStatusCallback(gnssCallback);
            }
        } catch (Exception ignored) {
        }
        gnssCallback = null;

        try {
            if (settingsReceiver != null) unregisterReceiver(settingsReceiver);
        } catch (Exception ignored) {
        }
        settingsReceiver = null;

        try {
            if (overlay != null && windowManager != null) {
                windowManager.removeView(overlay);
            }
        } catch (Exception ignored) {
        }
        overlay = null;
        dotView = null;
    }
}
