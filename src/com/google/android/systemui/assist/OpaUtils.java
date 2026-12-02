/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.util.ArraySet;
import android.view.RenderNodeAnimator;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/** Animation helpers for the Opa dots. */
public final class OpaUtils {
    static final Interpolator INTERPOLATOR_40_40 = new PathInterpolator(0.4f, 0f, 0.6f, 1f);
    static final Interpolator INTERPOLATOR_40_OUT = new PathInterpolator(0.4f, 0f, 1f, 1f);

    private static final int TRANSLATION_Y_DURATION_MS = 350;

    private OpaUtils() {}

    static ObjectAnimator getScaleObjectAnimator(
            View v, float factor, int duration, Interpolator interpolator) {
        ObjectAnimator animator =
                ObjectAnimator.ofPropertyValuesHolder(
                        v,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, factor),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, factor));
        animator.setDuration(duration);
        animator.setInterpolator(interpolator);
        return animator;
    }

    static Animator getLongestAnim(ArraySet<Animator> animators) {
        long longestDuration = Long.MIN_VALUE;
        Animator longestAnim = null;
        for (int i = animators.size() - 1; i >= 0; i--) {
            Animator animator = animators.valueAt(i);
            if (animator.getTotalDuration() > longestDuration) {
                longestDuration = animator.getTotalDuration();
                longestAnim = animator;
            }
        }
        return longestAnim;
    }

    static ObjectAnimator getAlphaObjectAnimator(
            View v, float alpha, int duration, int startDelay, Interpolator interpolator) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(v, View.ALPHA, alpha);
        animator.setInterpolator(interpolator);
        animator.setDuration(duration);
        animator.setStartDelay(startDelay);
        return animator;
    }

    static Animator getTranslationAnimatorX(View v, Interpolator interpolator, int duration) {
        RenderNodeAnimator animator = new RenderNodeAnimator(RenderNodeAnimator.TRANSLATION_X, 0);
        animator.setTarget(v);
        animator.setInterpolator(interpolator);
        animator.setDuration(duration);
        return animator;
    }

    static ObjectAnimator getTranslationObjectAnimatorX(
            View v, Interpolator interpolator, float deltaX, float startX, int duration) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(v, View.X, startX, startX + deltaX);
        animator.setInterpolator(interpolator);
        animator.setDuration(duration);
        return animator;
    }

    static ObjectAnimator getTranslationObjectAnimatorY(
            View v, Interpolator interpolator, float deltaY, float startY) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(v, View.Y, startY, startY + deltaY);
        animator.setInterpolator(interpolator);
        animator.setDuration(TRANSLATION_Y_DURATION_MS);
        return animator;
    }
}
