package com.minimal.dotted;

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
import android.util.DisplayMetrics;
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

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> activeCameras = new HashSet<>();

    private WindowManager windowManager;
    private FrameLayout overlay;
    private WindowManager.LayoutParams overlayParams;
    private PrivacyDotView dotView;

    private Prefs prefs;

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
    private int dotState = PrivacyDotView.STATE_OFF;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        isRunning = true;
        tornDown = false;
        prefs = Prefs.load(this);

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        displayManager = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        registerSettingsReceiver();
        createOverlay();
        registerSensors();
        readInitialStates();
        updateDot(true);
    }

    private void registerSettingsReceiver() {
        if (settingsReceiver != null) return;
        settingsReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                prefs = Prefs.load(DottedService.this);
                ensureGnssCallback();
                updateDot(true);
            }
        };
        IntentFilter filter = new IntentFilter(Prefs.ACTION_SETTINGS_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(settingsReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(settingsReceiver, filter);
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
                            updateDot(false);
                        });
                    }

                    @Override
                    public void onCameraAvailable(String cameraId) {
                        mainHandler.post(() -> {
                            activeCameras.remove(cameraId);
                            updateDot(false);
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
                            updateDot(false);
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
                        updateDot(false);
                    }

                    @Override
                    public void onDisplayRemoved(int displayId) {
                        screenRecording = readScreenRecordingActive();
                        updateDot(false);
                    }

                    @Override
                    public void onDisplayChanged(int displayId) {
                        boolean active = readScreenRecordingActive();
                        if (active != screenRecording) {
                            screenRecording = active;
                            updateDot(false);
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
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            gnssCallback = new GnssStatus.Callback() {
                @Override
                public void onStarted() {
                    mainHandler.post(() -> {
                        gnssActive = true;
                        updateDot(false);
                    });
                }

                @Override
                public void onStopped() {
                    mainHandler.post(() -> {
                        gnssActive = false;
                        updateDot(false);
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

    private int computeState() {
        if (!prefs.enabled) return PrivacyDotView.STATE_OFF;
        if (!activeCameras.isEmpty()) return PrivacyDotView.STATE_CAM;
        if (micActive) return PrivacyDotView.STATE_MIC;
        if (screenRecording) return PrivacyDotView.STATE_REC;
        if (gnssActive) return PrivacyDotView.STATE_LOC;
        return PrivacyDotView.STATE_OFF;
    }

    private void updateDot(boolean immediate) {
        int next = computeState();
        if (next == dotState && !immediate) return;
        dotState = next;
        if (dotView == null) return;

        dotView.setPrivacyState(next);
        dotView.animate().cancel();

        if (next != PrivacyDotView.STATE_OFF) {
            if (dotView.getVisibility() != View.VISIBLE) {
                dotView.setVisibility(View.VISIBLE);
                dotView.setAlpha(0f);
                dotView.setScaleX(0.35f);
                dotView.setScaleY(0.35f);
            }
            if (immediate) {
                dotView.setAlpha(1f);
                dotView.setScaleX(1f);
                dotView.setScaleY(1f);
            } else {
                dotView.animate()
                        .alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(380)
                        .setInterpolator(SpringEase.SPRING)
                        .start();
            }
        } else if (dotView.getVisibility() == View.VISIBLE) {
            if (immediate) {
                dotView.setAlpha(0f);
                dotView.setVisibility(View.GONE);
            } else {
                dotView.animate()
                        .alpha(0f).scaleX(0.35f).scaleY(0.35f)
                        .setDuration(220)
                        .setInterpolator(SpringEase.SMOOTH)
                        .withEndAction(() -> {
                            if (dotState == PrivacyDotView.STATE_OFF) {
                                dotView.setVisibility(View.GONE);
                            }
                        })
                        .start();
            }
        }
    }

    private void createOverlay() {
        if (overlay != null || windowManager == null) return;

        overlay = new FrameLayout(this);
        overlay.setClipChildren(false);
        overlay.setClipToPadding(false);

        dotView = new PrivacyDotView(this);
        dotView.setVisibility(View.GONE);
        overlay.addView(dotView, new FrameLayout.LayoutParams(dp(20), dp(20)));

        overlayParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayHeightPx(),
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
        } catch (Exception ignored) {
        }
    }

    private void positionOverlay() {
        if (overlay == null || overlayParams == null || dotView == null) return;

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int dotSize = dp(20);
        int height = overlayHeightPx();
        Rect cutout = readCutoutBounds();

        int left;
        int centerY;
        if (cutout != null) {
            left = cutout.right + dp(3);
            centerY = (cutout.top + cutout.bottom) / 2;
            height = Math.max(height, cutout.bottom + dp(6));
        } else {
            left = screenW - dp(46) - dotSize;
            centerY = height / 2;
        }
        left = Math.max(0, Math.min(screenW - dotSize, left));

        overlayParams.height = height;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dotView.getLayoutParams();
        lp.width = dotSize;
        lp.height = dotSize;
        lp.leftMargin = left;
        lp.topMargin = Math.max(0, centerY - dotSize / 2);
        dotView.setLayoutParams(lp);

        try {
            windowManager.updateViewLayout(overlay, overlayParams);
        } catch (Exception ignored) {
        }
    }

    private int overlayHeightPx() {
        return Math.max(dp(26), statusBarHeightPx());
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
