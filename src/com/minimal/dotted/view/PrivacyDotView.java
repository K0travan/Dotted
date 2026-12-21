package com.minimal.dotted.view;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/**
 * The access dot itself: a small filled circle that cross-fades between the iOS
 * privacy colours and breathes gently while active.
 */
public class PrivacyDotView extends View {
    public static final int STATE_OFF = 0;
    public static final int STATE_MIC = 1;
    public static final int STATE_CAM = 2;
    public static final int STATE_REC = 3;
    public static final int STATE_LOC = 4;

    public static final int COLOR_MIC = 0xFFFF9F0A; // orange
    public static final int COLOR_CAM = 0xFF30D158; // green
    public static final int COLOR_REC = 0xFFFF453A; // red
    public static final int COLOR_LOC = 0xFF0A84FF; // blue

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator argb = new ArgbEvaluator();
    private final float density;

    private int state = STATE_OFF;
    private int currentColor = COLOR_CAM;
    private boolean animationsEnabled = true;
    private float dotRadiusDp = 4.4f;
    private float breathAlpha = 1f;

    private ValueAnimator colorAnim;
    private ValueAnimator breathAnim;

    public PrivacyDotView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.FILL);
    }

    public int getPrivacyState() {
        return state;
    }

    public void setDotRadiusDp(float radiusDp) {
        if (Math.abs(dotRadiusDp - radiusDp) > 0.01f) {
            dotRadiusDp = radiusDp;
            invalidate();
        }
    }

    public void setAnimationsEnabled(boolean enabled) {
        if (animationsEnabled == enabled) return;
        animationsEnabled = enabled;
        if (!enabled) {
            if (colorAnim != null) colorAnim.cancel();
            if (state != STATE_OFF) currentColor = colorFor(state);
        }
        updateBreathLoop();
        invalidate();
    }

    public void setPrivacyState(int newState) {
        if (state == newState) return;
        int oldState = state;
        state = newState;

        if (newState != STATE_OFF) {
            int targetColor = colorFor(newState);
            if (oldState == STATE_OFF || !animationsEnabled) {
                if (colorAnim != null) colorAnim.cancel();
                currentColor = targetColor;
            } else {
                if (colorAnim != null) colorAnim.cancel();
                colorAnim = ValueAnimator.ofObject(argb, currentColor, targetColor);
                colorAnim.setDuration(280);
                colorAnim.setInterpolator(SpringEase.SMOOTH);
                colorAnim.addUpdateListener(a -> {
                    currentColor = (int) a.getAnimatedValue();
                    invalidate();
                });
                colorAnim.start();
            }
        }
        updateBreathLoop();
        invalidate();
    }

    private static int colorFor(int s) {
        switch (s) {
            case STATE_MIC: return COLOR_MIC;
            case STATE_CAM: return COLOR_CAM;
            case STATE_REC: return COLOR_REC;
            case STATE_LOC: return COLOR_LOC;
            default: return COLOR_CAM;
        }
    }

    private void updateBreathLoop() {
        boolean want = state != STATE_OFF && animationsEnabled && isAttachedToWindow();
        if (want) {
            if (breathAnim == null || !breathAnim.isRunning()) {
                breathAnim = ValueAnimator.ofFloat(1.0f, 0.72f);
                breathAnim.setDuration(1800);
                breathAnim.setRepeatCount(ValueAnimator.INFINITE);
                breathAnim.setRepeatMode(ValueAnimator.REVERSE);
                breathAnim.setInterpolator(new AccelerateDecelerateInterpolator());
                breathAnim.addUpdateListener(a -> {
                    breathAlpha = (float) a.getAnimatedValue();
                    invalidate();
                });
                breathAnim.start();
            }
        } else {
            if (breathAnim != null) {
                breathAnim.cancel();
                breathAnim = null;
            }
            breathAlpha = 1f;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateBreathLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (breathAnim != null) {
            breathAnim.cancel();
            breathAnim = null;
        }
        if (colorAnim != null) colorAnim.cancel();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = Math.max(1, Math.round(20f * density));
        setMeasuredDimension(
                resolveSize(size, widthMeasureSpec),
                resolveSize(size, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (state == STATE_OFF) return;
        int alpha = Math.max(0, Math.min(255, Math.round(255f * breathAlpha)));
        paint.setColor((alpha << 24) | (currentColor & 0x00FFFFFF));
        canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, dotRadiusDp * density, paint);
    }
}
