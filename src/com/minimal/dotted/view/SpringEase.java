package com.minimal.dotted.view;

import android.view.animation.Interpolator;

/**
 * Apple HIG / SwiftUI-matched animation curves.
 * - SPRING: SwiftUI balanced spring (response ~0.55s, damping ~0.82).
 * - SMOOTH: SwiftUI iOS 17+ smooth (critically damped, no bounce).
 */
public final class SpringEase {
    private SpringEase() {}

    /** Apple SwiftUI `.smooth` */
    public static final Interpolator SMOOTH = t -> {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        float inv = 1f - t;
        return 1f - inv * inv * inv * (0.65f + 0.35f * inv);
    };

    /** Apple SwiftUI balanced spring */
    public static final Interpolator SPRING = new Interpolator() {
        private static final float OMEGA = 10.6f;
        private static final float ZETA = 0.82f;

        @Override
        public float getInterpolation(float t) {
            if (t <= 0f) return 0f;
            if (t >= 1f) return 1f;
            float sq = (float) Math.sqrt(1f - ZETA * ZETA);
            float wd = OMEGA * sq;
            float decay = (float) Math.exp(-ZETA * OMEGA * t);
            return 1f - decay * ((float) Math.cos(wd * t) + (ZETA / sq) * (float) Math.sin(wd * t));
        }
    };
}
