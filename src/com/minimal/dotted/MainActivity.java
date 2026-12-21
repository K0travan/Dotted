package com.minimal.dotted;

import android.Manifest;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.minimal.dotted.view.PrivacyDotView;
import com.minimal.dotted.view.SpringEase;
import com.minimal.dotted.view.TypefaceHelper;

/**
 * Minimal iOS-style home page for Dotted:
 * master toggle, permissions, and a colour legend explaining each access dot.
 */
public class MainActivity extends Activity {
    private static final int REQ_LOCATION = 2001;

    private boolean darkMode;
    private int cBg;
    private int cCard;
    private int cSep;
    private int cText;
    private int cSub;
    private int cGreen;
    private int cBlue;
    private int cRed;
    private int cOrange;
    private int cSwitchOff;

    private float density;
    private Prefs prefs;

    private IosSwitch masterSwitch;
    private TextView headerPill;
    private TextView accStatus;
    private TextView locStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = Prefs.load(this);

        applyThemePalette();
        applySystemBars();
        setContentView(buildHomePage());
    }

    private void applyThemePalette() {
        int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        darkMode = night == Configuration.UI_MODE_NIGHT_YES;

        if (darkMode) {
            cBg = 0xFF000000;
            cCard = 0xFF1C1C1E;
            cSep = 0xFF38383A;
            cText = 0xFFFFFFFF;
            cSub = 0xFF98989F;
            cGreen = 0xFF30D158;
            cBlue = 0xFF0A84FF;
            cRed = 0xFFFF453A;
            cOrange = 0xFFFF9F0A;
            cSwitchOff = 0xFF39393D;
        } else {
            cBg = 0xFFF2F2F7;
            cCard = 0xFFFFFFFF;
            cSep = 0xFFE5E5EA;
            cText = 0xFF000000;
            cSub = 0xFF6C6C70;
            cGreen = 0xFF34C759;
            cBlue = 0xFF007AFF;
            cRed = 0xFFFF3B30;
            cOrange = 0xFFFF9500;
            cSwitchOff = 0xFFE9E9EB;
        }
    }

    private void applySystemBars() {
        Window w = getWindow();
        if (w == null) return;
        w.setStatusBarColor(cBg);
        w.setNavigationBarColor(cBg);
        int flags = w.getDecorView().getSystemUiVisibility();
        if (darkMode) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private ScrollView buildHomePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(40));
        scroll.addView(root, new ScrollView.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // ===== Header =====
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(makeText("Dotted", 34, cText, true));

        headerPill = makeText("Off", 11.5f, cSub, true);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = dp(10);
        titleRow.addView(headerPill, pillLp);
        titleCol.addView(titleRow);

        TextView tagline = makeText("Privacy indicators, at a glance.", 13.5f, cSub, false);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tagLp.topMargin = dp(2);
        titleCol.addView(tagline, tagLp);
        header.addView(titleCol);

        BrandMarkView mark = new BrandMarkView(this, darkMode);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(dp(62), dp(62));
        markLp.leftMargin = dp(12);
        header.addView(mark, markLp);

        root.addView(header);
        root.addView(space(20));

        // ===== Master switch =====
        LinearLayout toggleCard = makeCard();
        masterSwitch = new IosSwitch(this, prefs.enabled, cGreen, cSwitchOff);
        masterSwitch.setOnToggle(on -> {
            prefs.enabled = on;
            Prefs.setEnabled(this, on);
            updatePermissionStatus();
            if (on && !isAccessibilityEnabled()) {
                showAccessibilityDialog();
            }
        });
        toggleCard.addView(makeSwitchRow(
                "Show Access Dots",
                "A coloured dot appears at the top of the screen while a sensor is in use.",
                masterSwitch));
        root.addView(toggleCard);

        // ===== Permissions =====
        addSectionLabel(root, "PERMISSIONS");

        LinearLayout permsCard = makeCard();

        accStatus = makeText("Off", 12, cSub, true);
        permsCard.addView(makePermissionRow(
                "Accessibility Service",
                "Required to draw the dot above other apps",
                accStatus,
                v -> onAccessibilityRow()));

        addDivider(permsCard);

        locStatus = makeText("Off", 12, cSub, true);
        permsCard.addView(makePermissionRow(
                "Precise Location",
                "Optional — shows when GPS is in use",
                locStatus,
                v -> onLocationRow()));

        root.addView(permsCard);

        TextView permFooter = makeText(
                "Dotted uses Accessibility only to draw the dot. It cannot read screen content, text or passwords.",
                12, cSub, false);
        permFooter.setPadding(dp(4), dp(7), dp(4), 0);
        permFooter.setLineSpacing(dp(1.5f), 1f);
        root.addView(permFooter);

        // ===== Colour legend =====
        addSectionLabel(root, "WHAT THE COLOURS MEAN");

        LinearLayout legendCard = makeCard();
        addLegendRow(legendCard, PrivacyDotView.STATE_MIC,
                "Orange — Microphone", "An app is recording audio.");
        addDivider(legendCard);
        addLegendRow(legendCard, PrivacyDotView.STATE_CAM,
                "Green — Camera", "An app is using the camera.");
        addDivider(legendCard);
        addLegendRow(legendCard, PrivacyDotView.STATE_REC,
                "Red — Screen Recording", "Your screen is being recorded or cast.");
        addDivider(legendCard);
        addLegendRow(legendCard, PrivacyDotView.STATE_LOC,
                "Blue — Location", "An app is actively using GPS.");
        root.addView(legendCard);

        TextView legendFooter = makeText(
                "Only one dot shows at a time, in this order: camera, microphone, screen recording, location.",
                12, cSub, false);
        legendFooter.setPadding(dp(4), dp(7), dp(4), 0);
        legendFooter.setLineSpacing(dp(1.5f), 1f);
        root.addView(legendFooter);

        root.addView(space(24));
        TextView privacyNote = makeText(
                "No internet permission. Nothing leaves your device.", 12, cSub, false);
        privacyNote.setGravity(Gravity.CENTER);
        root.addView(privacyNote, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return scroll;
    }

    private void addSectionLabel(LinearLayout root, String text) {
        TextView t = makeText(text, 12, cSub, false);
        t.setTypeface(TypefaceHelper.getWeight(this, 600));
        t.setLetterSpacing(0.06f);
        t.setPadding(dp(4), dp(16), dp(4), dp(7));
        root.addView(t);
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(cCard, Color.TRANSPARENT, 16));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void addDivider(LinearLayout card) {
        View div = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        lp.leftMargin = dp(14);
        lp.rightMargin = dp(14);
        div.setLayoutParams(lp);
        div.setBackgroundColor(cSep);
        card.addView(div);
    }

    private LinearLayout makeSwitchRow(String title, String sub, IosSwitch sw) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, dp(12), 0);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(makeText(title, 15, cText, false));
        col.addView(makeText(sub, 12, cSub, false));

        row.addView(col);
        row.addView(sw, new LinearLayout.LayoutParams(dp(51), dp(31)));
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    private LinearLayout makePermissionRow(String title, String sub, TextView status,
                                           View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(12), dp(12));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, dp(10), 0);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(makeText(title, 15, cText, false));
        col.addView(makeText(sub, 12, cSub, false));

        row.addView(col);
        row.addView(status);

        TextView chev = makeText("›", 20, cSub, false);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chevLp.leftMargin = dp(7);
        row.addView(chev, chevLp);

        row.setOnClickListener(click);
        return row;
    }

    private void addLegendRow(LinearLayout card, int state, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));

        PrivacyDotView dot = new PrivacyDotView(this);
        dot.setAnimationsEnabled(false);
        dot.setDotRadiusDp(5.5f);
        dot.setPrivacyState(state);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(24), dp(24));
        dotLp.rightMargin = dp(10);
        row.addView(dot, dotLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(makeText(title, 15, cText, false));
        col.addView(makeText(sub, 12, cSub, false));

        row.addView(col);
        card.addView(row);
    }

    private void updatePermissionStatus() {
        boolean acc = isAccessibilityEnabled();
        boolean loc = hasFineLocation();
        styleStatus(accStatus, acc);
        styleStatus(locStatus, loc);

        if (headerPill != null) {
            String label;
            int color;
            int bg;
            if (acc && prefs.enabled) {
                label = "Active";
                color = cGreen;
                bg = darkMode ? 0x2630D158 : 0x1F34C759;
            } else if (acc) {
                label = "Paused";
                color = cOrange;
                bg = darkMode ? 0x26FF9F0A : 0x1FFF9500;
            } else {
                label = "Off";
                color = cSub;
                bg = darkMode ? 0x1AFFFFFF : 0x12000000;
            }
            headerPill.setText(label);
            headerPill.setTextColor(color);
            headerPill.setBackground(roundRect(bg, Color.TRANSPARENT, 999));
            headerPill.setPadding(dp(9), dp(3), dp(9), dp(3));
        }
    }

    private void styleStatus(TextView tv, boolean on) {
        if (tv == null) return;
        tv.setText(on ? "On" : "Off");
        tv.setTextColor(on ? cGreen : cSub);
        tv.setBackground(roundRect(
                on ? (darkMode ? 0x2630D158 : 0x1F34C759)
                        : (darkMode ? 0x1AFFFFFF : 0x12000000),
                Color.TRANSPARENT, 999));
        tv.setPadding(dp(9), dp(3), dp(9), dp(3));
    }

    private boolean isAccessibilityEnabled() {
        if (DottedService.isRunning) return true;
        try {
            int enabled = Settings.Secure.getInt(
                    getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0);
            if (enabled == 0) return false;
            String list = Settings.Secure.getString(
                    getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (list == null) return false;
            ComponentName cn = new ComponentName(this, DottedService.class);
            String flat = cn.flattenToString();
            String shortFlat = cn.flattenToShortString();
            for (String s : list.split(":")) {
                if (s.equalsIgnoreCase(flat) || s.equalsIgnoreCase(shortFlat)) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private boolean hasFineLocation() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void onAccessibilityRow() {
        if (isAccessibilityEnabled()) {
            openAccessibilitySettings();
        } else {
            showAccessibilityDialog();
        }
    }

    private void showAccessibilityDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Enable Dotted")
                .setMessage("Android requires the Accessibility service so Dotted can draw the dot above other apps.\n\n"
                        + "Dotted only draws the dot. It cannot read screen content, text or passwords.")
                .setPositiveButton("Open Settings", (d, w) -> openAccessibilitySettings())
                .setNegativeButton("Not Now", null)
                .show();
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception ignored) {
        }
    }

    private void onLocationRow() {
        if (hasFineLocation()) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQ_LOCATION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) {
            Prefs.notifyChanged(this);
            updatePermissionStatus();
            if (hasFineLocation()) {
                Toast.makeText(this, "Location access granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Location access is needed for the blue dot",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        prefs = Prefs.load(this);
        if (masterSwitch != null) masterSwitch.setChecked(prefs.enabled);
        updatePermissionStatus();
        // Let the service pick up permission changes made in system settings.
        Prefs.notifyChanged(this);
    }

    private TextView makeText(String text, float spSize, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, spSize);
        tv.setTextColor(color);
        tv.setTypeface(TypefaceHelper.getWeight(this, bold ? 600 : 400));
        return tv;
    }

    private View space(int dpVal) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(dpVal)));
        return v;
    }

    private GradientDrawable roundRect(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) g.setStroke(dp(1), stroke);
        return g;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private interface BoolCallback {
        void onChanged(boolean value);
    }

    /** iOS-style toggle switch with a spring thumb. */
    private static final class IosSwitch extends View {
        private boolean checked;
        private float progress;
        private final int onColor;
        private final int offColor;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private final ArgbEvaluator argb = new ArgbEvaluator();
        private BoolCallback cb;
        private ValueAnimator anim;

        IosSwitch(Context ctx, boolean initial, int onColor, int offColor) {
            super(ctx);
            this.checked = initial;
            this.progress = initial ? 1f : 0f;
            this.onColor = onColor;
            this.offColor = offColor;
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            thumbPaint.setColor(Color.WHITE);
            thumbPaint.setShadowLayer(4f, 0f, 1.5f, 0x33000000);
            setOnClickListener(v -> toggle());
        }

        void setOnToggle(BoolCallback cb) {
            this.cb = cb;
        }

        void setChecked(boolean value) {
            if (checked == value) return;
            checked = value;
            progress = value ? 1f : 0f;
            invalidate();
        }

        void toggle() {
            checked = !checked;
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(progress, checked ? 1f : 0f);
            anim.setDuration(340);
            anim.setInterpolator(SpringEase.SPRING);
            anim.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
            if (cb != null) cb.onChanged(checked);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h / 2f;
            float clamped = Math.max(0f, Math.min(1f, progress));
            trackPaint.setColor((int) argb.evaluate(clamped, offColor, onColor));
            trackRect.set(0f, 0f, w, h);
            canvas.drawRoundRect(trackRect, r, r, trackPaint);

            float pad = h * 0.08f;
            float thumbR = (h - pad * 2f) / 2f;
            float minCx = pad + thumbR;
            float maxCx = w - pad - thumbR;
            float cx = minCx + (maxCx - minCx) * clamped;
            canvas.drawCircle(cx, h / 2f, thumbR, thumbPaint);
        }
    }

    /** Rounded-square app mark: three coloured access dots. */
    private static final class BrandMarkView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean dark;
        private final float density;

        BrandMarkView(Context ctx, boolean dark) {
            super(ctx);
            this.dark = dark;
            this.density = ctx.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = w * 0.28f;
            RectF rect = new RectF(0, 0, w, h);

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, 0, w, h,
                    dark ? new int[]{0xFF2C2C2E, 0xFF1C1C1E}
                            : new int[]{0xFFFFFFFF, 0xFFE5E5EA},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, density * 0.8f));
            paint.setColor(dark ? 0x33FFFFFF : 0x16000000);
            float inset = paint.getStrokeWidth() / 2f;
            canvas.drawRoundRect(new RectF(inset, inset, w - inset, h - inset), r, r, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PrivacyDotView.COLOR_MIC);
            canvas.drawCircle(w * 0.34f, h * 0.38f, w * 0.085f, paint);
            paint.setColor(PrivacyDotView.COLOR_CAM);
            canvas.drawCircle(w * 0.66f, h * 0.38f, w * 0.085f, paint);
            paint.setColor(PrivacyDotView.COLOR_LOC);
            canvas.drawCircle(w * 0.50f, h * 0.67f, w * 0.085f, paint);
        }
    }
}
