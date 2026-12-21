package com.minimal.dotted;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Tiny preferences store for the single master toggle. */
public final class Prefs {
    public static final String ACTION_SETTINGS_CHANGED = "com.minimal.dotted.SETTINGS_CHANGED";

    private static final String NAME = "dotted";
    private static final String KEY_ENABLED = "enabled";

    public boolean enabled;

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static Prefs load(Context c) {
        Prefs p = new Prefs();
        p.enabled = sp(c).getBoolean(KEY_ENABLED, true);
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
}
