package com.minimal.dotted;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;

/** Preferences for the dot toggle, position, size and custom colours. */
public final class Prefs {
    public static final String ACTION_SETTINGS_CHANGED = "com.minimal.dotted.SETTINGS_CHANGED";

    private static final String NAME = "dotted";
    private static final String KEY_ENABLED = "enabled";

    public static final String KEY_DOT_COLOR_PREFIX = "dot_color_";
    public static final String KEY_DOT_TINT_PREFIX = "dot_tint_";
    public static final String KEY_OFFSET_X = "offset_x";
    public static final String KEY_OFFSET_Y = "offset_y";
    public static final String KEY_DOT_SIZE_DP = "dot_size_dp";

    public static final String[] COLOR_NAMES = {"mic", "cam", "rec", "loc"};
    public static final int[] DEFAULT_COLORS = {
            0xFFFF9F0A, // orange mic
            0xFF30D158, // green camera
            0xFFFF453A, // red screen recording
            0xFF0A84FF  // blue location
    };
    public static final float DEFAULT_TINT = 1.0f;
    public static final float DEFAULT_DOT_SIZE_DP = 9.0f;
    public static final int DEFAULT_OFFSET_X = 0;
    public static final int DEFAULT_OFFSET_Y = 0;

    public boolean enabled;
    public int[] baseColors = new int[4];
    public float[] tints = new float[4];
    public int offsetX;
    public int offsetY;
    public float dotSizeDp;

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static Prefs load(Context c) {
        Prefs p = new Prefs();
        SharedPreferences s = sp(c);
        p.enabled = s.getBoolean(KEY_ENABLED, true);
        for (int i = 0; i < 4; i++) {
            p.baseColors[i] = s.getInt(KEY_DOT_COLOR_PREFIX + COLOR_NAMES[i], DEFAULT_COLORS[i]);
            p.tints[i] = s.getFloat(KEY_DOT_TINT_PREFIX + COLOR_NAMES[i], DEFAULT_TINT);
        }
        p.offsetX = s.getInt(KEY_OFFSET_X, DEFAULT_OFFSET_X);
        p.offsetY = s.getInt(KEY_OFFSET_Y, DEFAULT_OFFSET_Y);
        p.dotSizeDp = s.getFloat(KEY_DOT_SIZE_DP, DEFAULT_DOT_SIZE_DP);
        return p;
    }

    public static void setEnabled(Context c, boolean enabled) {
        sp(c).edit().putBoolean(KEY_ENABLED, enabled).apply();
        notifyChanged(c);
    }

    /** Asks the running service to reload preferences and re-check permissions. */
    public static void notifyChanged(Context c) {
        Intent intent = new Intent(ACTION_SETTINGS_CHANGED);
        intent.setPackage(c.getPackageName());
        c.sendBroadcast(intent);
    }

    /**
     * Applies the tint/saturation control to a chosen RGB colour.
     * tint 0.0 -> pastel (low saturation, bright), tint 1.0 -> vivid original colour.
     */
    public static int resolveColor(int rgb, float tint) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        float[] hsv = new float[3];
        Color.RGBToHSV(r, g, b, hsv);
        float t = Math.max(0f, Math.min(1f, tint));
        float baseSat = hsv[1];
        float pastelSat = Math.min(baseSat, 0.32f);
        float sat = pastelSat + (baseSat - pastelSat) * t;
        float val = 1f + (hsv[2] - 1f) * t;
        int out = Color.HSVToColor(new float[]{hsv[0], sat, val});
        return 0xFF000000 | (out & 0x00FFFFFF);
    }

    /** Resolved display colour for state index 0..3 (mic, camera, screen, location). */
    public static int resolvedColor(int[] baseColors, float[] tints, int index) {
        return resolveColor(baseColors[index], tints[index]);
    }
}
