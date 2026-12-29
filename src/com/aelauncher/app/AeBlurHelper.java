package com.aelauncher.app;

import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.util.SparseArray;
import android.view.View;

import java.util.WeakHashMap;

/**
 * Applies smooth hardware-accelerated RenderEffect blur on Android 12+ (API 31+)
 * with quantized, cached RenderEffect instances to avoid per-frame allocations
 * and redundant GPU render-node invalidations during swipe gestures.
 */
public final class AeBlurHelper {

    public static final float DRAWER_MAX_BLUR_DP = 12f;
    public static final float FOLDER_BLUR_DP = 12f;
    private static final int STEP_DP = 2;

    private static final SparseArray<RenderEffect> sEffectCache = new SparseArray<>();
    private static final WeakHashMap<View, Integer> sLastStep = new WeakHashMap<>();

    private AeBlurHelper() {
    }

    public static void setBlur(View target, float radiusDp) {
        setBlur(target, radiusDp, AeSettings.isDrawerBlurEnabled(target.getContext()));
    }

    public static void setBlur(View target, float radiusDp, boolean enabled) {
        if (target == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        try {
            int step = (!enabled || radiusDp <= 0.5f)
                    ? 0
                    : (Math.round(radiusDp / STEP_DP) * STEP_DP);
            Integer prev = sLastStep.get(target);
            if (prev != null && prev == step) {
                return;
            }
            sLastStep.put(target, step);
            if (step == 0) {
                target.setRenderEffect(null);
                return;
            }
            RenderEffect effect = sEffectCache.get(step);
            if (effect == null) {
                float radiusPx = step * target.getResources().getDisplayMetrics().density;
                effect = RenderEffect.createBlurEffect(
                        radiusPx, radiusPx, Shader.TileMode.CLAMP);
                sEffectCache.put(step, effect);
            }
            target.setRenderEffect(effect);
        } catch (Throwable ignored) {
        }
    }

    public static void clearBlur(View target) {
        if (target == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        try {
            Integer prev = sLastStep.put(target, 0);
            if (prev == null || prev != 0) {
                target.setRenderEffect(null);
            }
        } catch (Throwable ignored) {
        }
    }
}
