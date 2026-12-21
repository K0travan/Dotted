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
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.minimal.dotted.view.PrivacyDotView;
import com.minimal.dotted.view.SpringEase;
import com.minimal.dotted.view.TypefaceHelper;

import java.util.Locale;

/**
 * Minimal iOS-style home page for Dotted:
 * master toggle, permissions, colour legend, colour/position/size controls
 * and keep-alive settings.
 */
public class MainActivity extends Activity {
    private static final int REQ_LOCATION = 2001;

    private static final int MIN_DOT_SIZE_DP = 4;
    private static final int MAX_DOT_SIZE_DP = 18;
    private static final int MIN_OFFSET_X_DP = -260;
    private static final int MAX_OFFSET_X_DP = 260;
    private static final int MIN_OFFSET_Y_DP = -24;
    private static final int MAX_OFFSET_Y_DP = 240;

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
    private int cTrackOff;

    private float density;
    private Prefs prefs;

    private IosSwitch masterSwitch;
    private TextView headerPill;
    private TextView accStatus;
    private TextView locStatus;
    private TextView batteryStatus;

    private final PrivacyDotView[] legendDots = new PrivacyDotView[4];
    private final PrivacyDotView[] colorDots = new PrivacyDotView[4];
    private final PrivacyDotView[] previewDots = new PrivacyDotView[4];
    private final TextView[] colorSubs = new TextView[4];

    private SliderRow offsetXRow;
    private SliderRow offsetYRow;
    private SliderRow dotSizeRow;
    private View appearanceResetDivider;
    private View appearanceResetRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = Prefs.load(this);

        applyThemePalette();
        applySystemBars();
        setContentView(buildHomePage());
        refreshLegendDots();
        refreshAppearanceReset();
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
            cTrackOff = 0xFF3A3A3C;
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
            cTrackOff = 0xFFD1D1D6;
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
        scroll.setVerticalScrollBarEnabled(false);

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
        permsCard.addView(makeActionRow(
                "Accessibility Service",
                "Required to draw the dot above other apps",
                accStatus,
                v -> onAccessibilityRow()));

        addDivider(permsCard);

        locStatus = makeText("Off", 12, cSub, true);
        permsCard.addView(makeActionRow(
                "Precise Location",
                "Optional — shows when GPS is in use",
                locStatus,
                v -> onLocationRow()));

        root.addView(permsCard);

        addFooter(root, "Dotted uses Accessibility only to draw the dot. It cannot read screen content, text or passwords.");

        // ===== Colour legend =====
        addSectionLabel(root, "WHAT THE COLOURS MEAN");

        LinearLayout legendCard = makeCard();
        addLegendRow(legendCard, 0, "Orange — Microphone", "An app is recording audio.");
        addDivider(legendCard);
        addLegendRow(legendCard, 1, "Green — Camera", "An app is using the camera.");
        addDivider(legendCard);
        addLegendRow(legendCard, 2, "Red — Screen Recording", "Your screen is being recorded or cast.");
        addDivider(legendCard);
        addLegendRow(legendCard, 3, "Blue — Location", "An app is actively using GPS.");
        addDivider(legendCard);
        legendCard.addView(makePreviewButtonRow());
        root.addView(legendCard);

        addFooter(root, "Only one dot shows at a time, in this order: camera, microphone, screen recording, location. "
                + "Tap a preview button to show each dot for "
                + (DottedService.PREVIEW_DURATION_MS / 1000) + " seconds.");

        // ===== Dot colours =====
        addSectionLabel(root, "DOT COLOURS");

        LinearLayout colorCard = makeCard();
        String[] colorTitles = {"Microphone", "Camera", "Screen Recording", "Location"};
        for (int i = 0; i < 4; i++) {
            if (i > 0) addDivider(colorCard);
            addColorRow(colorCard, i, colorTitles[i]);
        }
        root.addView(colorCard);

        addFooter(root, "Tap a colour to mix your own RGB values. The tint slider below the colour controls saturation — lower is pastel, higher is vivid.");

        // ===== Position & size =====
        addSectionLabel(root, "POSITION & SIZE");

        LinearLayout appearanceCard = makeCard();
        offsetXRow = addSliderRow(appearanceCard,
                "Horizontal Position", "Move left or right from the default spot",
                MIN_OFFSET_X_DP, MAX_OFFSET_X_DP, prefs.offsetX, cBlue,
                v -> (v > 0 ? "+" : "") + v + " dp",
                v -> {
                    prefs.offsetX = v;
                    Prefs.sp(this).edit().putInt(Prefs.KEY_OFFSET_X, v).apply();
                    Prefs.notifyChanged(this);
                    refreshAppearanceReset();
                });
        addDivider(appearanceCard);
        offsetYRow = addSliderRow(appearanceCard,
                "Vertical Position", "Move up or down from the default spot",
                MIN_OFFSET_Y_DP, MAX_OFFSET_Y_DP, prefs.offsetY, cBlue,
                v -> (v > 0 ? "+" : "") + v + " dp",
                v -> {
                    prefs.offsetY = v;
                    Prefs.sp(this).edit().putInt(Prefs.KEY_OFFSET_Y, v).apply();
                    Prefs.notifyChanged(this);
                    refreshAppearanceReset();
                });
        addDivider(appearanceCard);
        dotSizeRow = addSliderRow(appearanceCard,
                "Dot Size", "Diameter of the dot",
                MIN_DOT_SIZE_DP, MAX_DOT_SIZE_DP, Math.round(prefs.dotSizeDp), cGreen,
                v -> v + " dp",
                v -> {
                    prefs.dotSizeDp = (float) v;
                    Prefs.sp(this).edit().putFloat(Prefs.KEY_DOT_SIZE_DP, prefs.dotSizeDp).apply();
                    Prefs.notifyChanged(this);
                    refreshLegendDots();
                    refreshAppearanceReset();
                });

        appearanceResetDivider = new View(this);
        LinearLayout.LayoutParams rdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        rdLp.leftMargin = dp(14);
        rdLp.rightMargin = dp(14);
        appearanceResetDivider.setLayoutParams(rdLp);
        appearanceResetDivider.setBackgroundColor(cSep);
        appearanceCard.addView(appearanceResetDivider);

        TextView resetBtn = makeText("Reset Position & Size", 14, cBlue, true);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(dp(14), dp(13), dp(14), dp(13));
        resetBtn.setOnClickListener(v -> resetAppearance());
        appearanceResetRow = resetBtn;
        appearanceCard.addView(resetBtn);

        root.addView(appearanceCard);

        addFooter(root, "Offsets are measured from the dot's default spot — beside the camera cutout, or the top-right corner when there is no cutout.");

        // ===== Keep alive =====
        String brand = detectOemBrand();
        addSectionLabel(root, "KEEP DOTTED RUNNING");

        LinearLayout keepCard = makeCard();

        batteryStatus = makeText("Optimized", 12, cSub, true);
        keepCard.addView(makeActionRow(
                "Battery Optimization",
                "Allow Dotted to run without background limits",
                batteryStatus,
                v -> requestIgnoreBatteryOptimization()));

        addDivider(keepCard);

        keepCard.addView(makeActionRow(
                "Autostart / Background Activity",
                "Open " + brand + " startup controls",
                null,
                v -> openOemAutostartSettings()));

        addDivider(keepCard);

        keepCard.addView(makeActionRow(
                "App Info",
                "Battery → Unrestricted for Dotted",
                null,
                v -> openAppInfoSettings()));

        root.addView(keepCard);

        addFooter(root, getOemInstructions(brand));

        root.addView(space(24));
        TextView privacyNote = makeText(
                "No internet permission. Nothing leaves your device.", 12, cSub, false);
        privacyNote.setGravity(Gravity.CENTER);
        root.addView(privacyNote, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return scroll;
    }

    private void addFooter(LinearLayout root, String text) {
        TextView footer = makeText(text, 12, cSub, false);
        footer.setPadding(dp(4), dp(7), dp(4), 0);
        footer.setLineSpacing(dp(1.5f), 1f);
        root.addView(footer);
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

    private LinearLayout makeActionRow(String title, String sub, TextView status,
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
        if (status != null) row.addView(status);

        TextView chev = makeText("›", 20, cSub, false);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chevLp.leftMargin = dp(7);
        row.addView(chev, chevLp);

        row.setOnClickListener(click);
        return row;
    }

    private void addLegendRow(LinearLayout card, int index, String title, String sub) {
        int state = index + 1;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));

        PrivacyDotView dot = new PrivacyDotView(this);
        dot.setAnimationsEnabled(false);
        dot.setDotRadiusDp(Math.max(2f, prefs.dotSizeDp / 2f));
        dot.setStateColor(state, Prefs.resolvedColor(prefs.baseColors, prefs.tints, index));
        dot.setPrivacyState(state);
        legendDots[index] = dot;
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(26), dp(26));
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

    private LinearLayout makePreviewButtonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));

        String[] labels = {"Mic", "Camera", "Screen", "Location"};
        for (int i = 0; i < 4; i++) {
            final int index = i;
            LinearLayout btn = new LinearLayout(this);
            btn.setOrientation(LinearLayout.VERTICAL);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(dp(4), dp(8), dp(4), dp(7));
            btn.setBackground(roundRect(darkMode ? 0xFF2C2C2E : 0xFFF2F2F7, Color.TRANSPARENT, 10));

            int state = i + 1;
            PrivacyDotView dot = new PrivacyDotView(this);
            dot.setAnimationsEnabled(false);
            dot.setDotRadiusDp(4f);
            dot.setStateColor(state, Prefs.resolvedColor(prefs.baseColors, prefs.tints, i));
            dot.setPrivacyState(state);
            previewDots[i] = dot;
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(16), dp(16));
            dotLp.bottomMargin = dp(3);
            btn.addView(dot, dotLp);

            TextView label = makeText(labels[i], 11, cText, false);
            label.setSingleLine(true);
            btn.addView(label);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) blp.leftMargin = dp(6);
            row.addView(btn, blp);

            btn.setContentDescription("Preview " + labels[i] + " dot");
            btn.setOnClickListener(v -> previewDot(index));
        }
        return row;
    }

    private void previewDot(int index) {
        if (!DottedService.isRunning) {
            Toast.makeText(this, "Enable Accessibility Service to preview dots",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(DottedService.ACTION_PREVIEW);
        intent.setPackage(getPackageName());
        intent.putExtra(DottedService.EXTRA_PREVIEW_STATE, index + 1);
        sendBroadcast(intent);
    }

    private void addColorRow(LinearLayout card, int index, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(12), dp(11));

        int state = index + 1;
        PrivacyDotView swatch = new PrivacyDotView(this);
        swatch.setAnimationsEnabled(false);
        swatch.setDotRadiusDp(5.5f);
        swatch.setStateColor(state, Prefs.resolvedColor(prefs.baseColors, prefs.tints, index));
        swatch.setPrivacyState(state);
        colorDots[index] = swatch;
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        swLp.rightMargin = dp(12);
        row.addView(swatch, swLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(makeText(title, 15, cText, false));
        TextView sub = makeText("", 12, cSub, false);
        colorSubs[index] = sub;
        col.addView(sub);
        row.addView(col);

        TextView chev = makeText("›", 20, cSub, false);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chevLp.leftMargin = dp(7);
        row.addView(chev, chevLp);

        row.setOnClickListener(v -> showColorEditor(index));
        card.addView(row);
    }

    private SliderRow addSliderRow(LinearLayout parent, String title, String sub,
                                   int min, int max, int initial, int activeColor,
                                   IntFormat format, IntCallback onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(7));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(makeText(title, 15, cText, false));
        if (sub != null) col.addView(makeText(sub, 12, cSub, false));
        top.addView(col);

        int clamped = Math.max(min, Math.min(max, initial));
        TextView valueView = makeText(format.format(clamped), 13, cSub, true);
        top.addView(valueView);
        row.addView(top);

        IosSlider slider = new IosSlider(this, min, max, clamped, activeColor, cTrackOff);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(36));
        slp.topMargin = dp(2);
        row.addView(slider, slp);

        SliderRow sr = new SliderRow(slider, valueView, format);
        slider.setListener((s, value, fromUser) -> {
            sr.valueView.setText(sr.format.format(value));
            if (fromUser && onChange != null) onChange.onChanged(value);
        });

        parent.addView(row);
        return sr;
    }

    private static final class SliderRow {
        final IosSlider slider;
        final TextView valueView;
        final IntFormat format;

        SliderRow(IosSlider slider, TextView valueView, IntFormat format) {
            this.slider = slider;
            this.valueView = valueView;
            this.format = format;
        }

        void setValue(int value) {
            slider.setValue(value);
            valueView.setText(format.format(slider.getValue()));
        }
    }

    private void refreshLegendDots() {
        float radius = Math.max(2f, prefs.dotSizeDp / 2f);
        for (int i = 0; i < 4; i++) {
            int state = i + 1;
            int resolved = Prefs.resolvedColor(prefs.baseColors, prefs.tints, i);
            if (legendDots[i] != null) {
                legendDots[i].setDotRadiusDp(radius);
                legendDots[i].setStateColor(state, resolved);
            }
            if (colorDots[i] != null) {
                colorDots[i].setStateColor(state, resolved);
            }
            if (previewDots[i] != null) {
                previewDots[i].setStateColor(state, resolved);
            }
            if (colorSubs[i] != null) {
                int hex = prefs.baseColors[i] & 0x00FFFFFF;
                int tintPct = Math.round(prefs.tints[i] * 100f);
                colorSubs[i].setText(String.format(Locale.US,
                        "#%06X  ·  Tint %d%%", hex, tintPct));
            }
        }
    }

    private void refreshAppearanceReset() {
        boolean changed = prefs.offsetX != Prefs.DEFAULT_OFFSET_X
                || prefs.offsetY != Prefs.DEFAULT_OFFSET_Y
                || Math.abs(prefs.dotSizeDp - Prefs.DEFAULT_DOT_SIZE_DP) > 0.01f;
        int vis = changed ? View.VISIBLE : View.GONE;
        if (appearanceResetDivider != null) appearanceResetDivider.setVisibility(vis);
        if (appearanceResetRow != null) appearanceResetRow.setVisibility(vis);
    }

    private void resetAppearance() {
        prefs.offsetX = Prefs.DEFAULT_OFFSET_X;
        prefs.offsetY = Prefs.DEFAULT_OFFSET_Y;
        prefs.dotSizeDp = Prefs.DEFAULT_DOT_SIZE_DP;
        Prefs.sp(this).edit()
                .putInt(Prefs.KEY_OFFSET_X, Prefs.DEFAULT_OFFSET_X)
                .putInt(Prefs.KEY_OFFSET_Y, Prefs.DEFAULT_OFFSET_Y)
                .putFloat(Prefs.KEY_DOT_SIZE_DP, Prefs.DEFAULT_DOT_SIZE_DP)
                .apply();
        if (offsetXRow != null) offsetXRow.setValue(Prefs.DEFAULT_OFFSET_X);
        if (offsetYRow != null) offsetYRow.setValue(Prefs.DEFAULT_OFFSET_Y);
        if (dotSizeRow != null) dotSizeRow.setValue(Math.round(Prefs.DEFAULT_DOT_SIZE_DP));
        Prefs.notifyChanged(this);
        refreshLegendDots();
        refreshAppearanceReset();
    }

    private void showColorEditor(int index) {
        final int state = index + 1;
        final String[] titles = {"Microphone", "Camera", "Screen Recording", "Location"};
        final int defColor = Prefs.DEFAULT_COLORS[index];

        final int[] rgb = {
                (prefs.baseColors[index] >> 16) & 0xFF,
                (prefs.baseColors[index] >> 8) & 0xFF,
                prefs.baseColors[index] & 0xFF
        };
        final int[] tintPct = {Math.round(prefs.tints[index] * 100f)};

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(8), dp(12), dp(4));

        PrivacyDotView preview = new PrivacyDotView(this);
        preview.setAnimationsEnabled(false);
        preview.setDotRadiusDp(13f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(58), dp(58));
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        plp.topMargin = dp(2);
        content.addView(preview, plp);

        TextView readout = makeText("", 12.5f, cSub, true);
        readout.setGravity(Gravity.CENTER);
        readout.setPadding(0, dp(4), 0, dp(8));
        content.addView(readout);

        final Runnable apply = () -> {
            int base = 0xFF000000 | Color.rgb(rgb[0], rgb[1], rgb[2]);
            float tint = tintPct[0] / 100f;
            int resolved = Prefs.resolveColor(base, tint);
            preview.setStateColor(state, resolved);
            preview.setPrivacyState(state);
            readout.setText(String.format(Locale.US,
                    "#%06X  ·  Tint %d%%", base & 0x00FFFFFF, tintPct[0]));
            prefs.baseColors[index] = base;
            prefs.tints[index] = tint;
            Prefs.sp(MainActivity.this).edit()
                    .putInt(Prefs.KEY_DOT_COLOR_PREFIX + Prefs.COLOR_NAMES[index], base)
                    .putFloat(Prefs.KEY_DOT_TINT_PREFIX + Prefs.COLOR_NAMES[index], tint)
                    .apply();
            Prefs.notifyChanged(MainActivity.this);
            refreshLegendDots();
        };

        final SliderRow[] sliders = new SliderRow[4];
        final String[] rgbTitles = {"Red", "Green", "Blue"};
        final IntFormat byteFormat = v -> String.valueOf(v);

        for (int c = 0; c < 3; c++) {
            final int channel = c;
            int active = c == 0 ? cRed : (c == 1 ? cGreen : cBlue);
            sliders[c] = addSliderRow(content, rgbTitles[c], null,
                    0, 255, rgb[c], active, byteFormat, v -> {
                        rgb[channel] = v;
                        apply.run();
                    });
        }

        View sep = new View(this);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        sepLp.leftMargin = dp(14);
        sepLp.rightMargin = dp(14);
        sepLp.topMargin = dp(2);
        sepLp.bottomMargin = dp(2);
        sep.setLayoutParams(sepLp);
        sep.setBackgroundColor(cSep);
        content.addView(sep);

        sliders[3] = addSliderRow(content, "Tint",
                "Lower is pastel · Higher is vivid",
                0, 100, tintPct[0], cGreen,
                v -> v + "%", v -> {
                    tintPct[0] = v;
                    apply.run();
                });

        apply.run();

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle(titles[index] + " Colour")
                .setView(content)
                .setPositiveButton("Done", null)
                .setNeutralButton("Reset", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener(v -> {
                    rgb[0] = (defColor >> 16) & 0xFF;
                    rgb[1] = (defColor >> 8) & 0xFF;
                    rgb[2] = defColor & 0xFF;
                    tintPct[0] = Math.round(Prefs.DEFAULT_TINT * 100f);
                    sliders[0].setValue(rgb[0]);
                    sliders[1].setValue(rgb[1]);
                    sliders[2].setValue(rgb[2]);
                    sliders[3].setValue(tintPct[0]);
                    apply.run();
                }));
        dialog.show();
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

        updateKeepAliveStatus();
    }

    private void updateKeepAliveStatus() {
        if (batteryStatus == null) return;
        boolean unrestricted = isIgnoringBatteryOptimizations();
        batteryStatus.setText(unrestricted ? "Unrestricted" : "Optimized");
        batteryStatus.setTextColor(unrestricted ? cGreen : cOrange);
        batteryStatus.setBackground(roundRect(
                unrestricted
                        ? (darkMode ? 0x2630D158 : 0x1F34C759)
                        : (darkMode ? 0x26FF9F0A : 0x1FFF9500),
                Color.TRANSPARENT, 999));
        batteryStatus.setPadding(dp(9), dp(3), dp(9), dp(3));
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

    private boolean isIgnoringBatteryOptimizations() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception ignored) {
            return false;
        }
    }

    private void onAccessibilityRow() {
        if (isAccessibilityEnabled()) {
            openAccessibilitySettings();
        } else {
            showAccessibilityDialog();
        }
    }

    private void showAccessibilityDialog() {
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Enable Dotted")
                .setMessage("Android requires the Accessibility service so Dotted can draw the dot above other apps.\n\n"
                        + "Dotted only draws the dot. It cannot read screen content, text or passwords.")
                .setPositiveButton("Open Settings", (d, w) -> openAccessibilitySettings())
                .setNegativeButton("Not Now", null)
                .show();
    }

    private int dialogTheme() {
        return darkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception ignored) {
        }
    }

    private void onLocationRow() {
        if (hasFineLocation()) {
            openAppInfoSettings();
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQ_LOCATION);
        }
    }

    private void requestIgnoreBatteryOptimization() {
        if (isIgnoringBatteryOptimizations()) {
            openBatteryOptimizationSettings();
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            openBatteryOptimizationSettings();
        }
    }

    private void openBatteryOptimizationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Exception e) {
            openAppInfoSettings();
        }
    }

    private void openAppInfoSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private String detectOemBrand() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) return "Xiaomi / HyperOS";
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) return "Oppo / ColorOS";
        if (m.contains("vivo") || m.contains("iqoo")) return "Vivo / Funtouch";
        if (m.contains("samsung")) return "Samsung / One UI";
        if (m.contains("motorola") || m.contains("moto")) return "Motorola";
        return "Android";
    }

    private String getOemInstructions(String brand) {
        if (brand.startsWith("Xiaomi")) {
            return "1. Enable Autostart for Dotted.\n2. Battery saver → No restrictions.\n3. Lock Dotted in Recents so MIUI / HyperOS won't kill it.";
        } else if (brand.startsWith("Oppo")) {
            return "1. Allow Auto-launch & Associated startup.\n2. Battery usage → Allow background activity.\n3. Disable Sleep Standby Optimization.";
        } else if (brand.startsWith("Vivo")) {
            return "1. Enable Autostart in iManager / Background power.\n2. Battery → High background power consumption → Allow Dotted.";
        } else if (brand.startsWith("Samsung")) {
            return "1. Battery → Unrestricted for Dotted.\n2. Device Care → Background usage limits → Add Dotted to Never sleeping apps.";
        } else if (brand.startsWith("Motorola")) {
            return "1. Battery → Unrestricted for Dotted.\n2. In Recents, tap Dotted's icon and choose Lock so it keeps running after you clear apps.";
        }
        return "Set Battery usage to Unrestricted in App Info so Android never pauses Dotted's Accessibility overlay in the background.";
    }

    private void openOemAutostartSettings() {
        String[][] candidates = new String[][]{
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"},
                {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
                {"com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"},
                {"com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"}
        };
        for (String[] c : candidates) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        openBatteryOptimizationSettings();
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
        if (offsetXRow != null) offsetXRow.setValue(prefs.offsetX);
        if (offsetYRow != null) offsetYRow.setValue(prefs.offsetY);
        if (dotSizeRow != null) dotSizeRow.setValue(Math.round(prefs.dotSizeDp));
        refreshLegendDots();
        refreshAppearanceReset();
        updatePermissionStatus();
        // Let the service pick up permission / keep-alive changes made in system settings.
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

    private interface IntCallback {
        void onChanged(int value);
    }

    private interface IntFormat {
        String format(int value);
    }

    private interface SliderListener {
        void onProgressChanged(IosSlider slider, int value, boolean fromUser);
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

    /** iOS-style slider: thin rounded track, filled active portion, white thumb. */
    private static final class IosSlider extends View {
        private final int min;
        private final int max;
        private int value;
        private final int activeColor;
        private final int inactiveColor;
        private final float density;
        private SliderListener listener;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean tracking;

        IosSlider(Context ctx, int min, int max, int value, int activeColor, int inactiveColor) {
            super(ctx);
            this.min = min;
            this.max = max;
            this.value = Math.max(min, Math.min(max, value));
            this.activeColor = activeColor;
            this.inactiveColor = inactiveColor;
            this.density = ctx.getResources().getDisplayMetrics().density;
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            thumbPaint.setColor(Color.WHITE);
            thumbPaint.setShadowLayer(3.5f * density, 0f, 1.2f * density, 0x38000000);
        }

        void setListener(SliderListener listener) {
            this.listener = listener;
        }

        int getValue() {
            return value;
        }

        void setValue(int value) {
            int clamped = Math.max(min, Math.min(max, value));
            if (this.value == clamped) return;
            this.value = clamped;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = resolveSize(Math.round(200f * density), widthMeasureSpec);
            int h = resolveSize(Math.round(36f * density), heightMeasureSpec);
            setMeasuredDimension(w, h);
        }

        private float thumbRadius() {
            return 9.5f * density;
        }

        private float fraction() {
            if (max == min) return 0f;
            return (value - min) / (float) (max - min);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cy = h / 2f;
            float thumbR = thumbRadius();
            float trackH = 4f * density;

            float left = thumbR;
            float right = Math.max(left, w - thumbR);
            float cx = left + (right - left) * fraction();

            trackPaint.setColor(inactiveColor);
            rect.set(0f, cy - trackH / 2f, w, cy + trackH / 2f);
            canvas.drawRoundRect(rect, trackH / 2f, trackH / 2f, trackPaint);

            fillPaint.setColor(activeColor);
            rect.set(0f, cy - trackH / 2f, Math.max(trackH, cx), cy + trackH / 2f);
            canvas.drawRoundRect(rect, trackH / 2f, trackH / 2f, fillPaint);

            canvas.drawCircle(cx, cy, thumbR, thumbPaint);
        }

        private void updateFromX(float x) {
            float w = getWidth();
            float thumbR = thumbRadius();
            float left = thumbR;
            float right = Math.max(left + 1f, w - thumbR);
            float f = Math.max(0f, Math.min(1f, (x - left) / (right - left)));
            int newValue = Math.round(min + f * (max - min));
            if (newValue != value) {
                value = newValue;
                invalidate();
                if (listener != null) listener.onProgressChanged(this, value, true);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    tracking = true;
                    requestParentDisallowIntercept(true);
                    updateFromX(event.getX());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (tracking) updateFromX(event.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (tracking) updateFromX(event.getX());
                    tracking = false;
                    requestParentDisallowIntercept(false);
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }

        private void requestParentDisallowIntercept(boolean disallow) {
            ViewParent p = getParent();
            if (p != null) p.requestDisallowInterceptTouchEvent(disallow);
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
