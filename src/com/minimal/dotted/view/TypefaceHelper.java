package com.minimal.dotted.view;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.util.SparseArray;

/** Loads the bundled Inter variable font (SIL OFL) with continuous weights. */
public final class TypefaceHelper {
    private static final SparseArray<Typeface> cache = new SparseArray<>();

    private TypefaceHelper() {}

    public static Typeface getWeight(Context ctx, int weight) {
        weight = Math.max(100, Math.min(900, weight));
        int key = Math.round(weight / 10f) * 10;
        Typeface cached = cache.get(key);
        if (cached != null) return cached;

        Typeface tf = null;
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                tf = new Typeface.Builder(ctx.getAssets(), "fonts/InterVariable.ttf")
                        .setFontVariationSettings("'wght' " + key)
                        .build();
            } catch (Exception ignored) {
                tf = null;
            }
        }
        if (tf == null) {
            tf = Typeface.create("sans-serif", key >= 600 ? Typeface.BOLD : Typeface.NORMAL);
        }
        cache.put(key, tf);
        return tf;
    }
}
