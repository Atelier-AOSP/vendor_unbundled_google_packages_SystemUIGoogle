/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.BlendMode;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Region;
import android.util.Log;
import android.util.MathUtils;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewRootImpl;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.plugins.DarkIconDispatcher;

import com.google.android.systemui.res.R;

import java.util.Optional;

import javax.inject.Inject;
import javax.inject.Named;

/** Controls the scrim strip shown behind the assistant UI while it is invoked. */
@SysUISingleton
public class ScrimController {
    private static final String TAG = "ScrimController";

    private static final LinearInterpolator ALPHA_INTERPOLATOR = new LinearInterpolator();
    private static final long ALPHA_ANIMATION_DURATION_MS = 300;

    // Median lightness at or below which the background counts as dark.
    static final float DARK_LIGHTNESS_THRESHOLD = 0.4f;

    /** Notified when the scrim visibility changes. */
    interface VisibilityListener {
        void onVisibilityChanged(int visibility);
    }

    private final View mScrimView;
    private final LightnessProvider mLightnessProvider;

    private ValueAnimator mAlphaAnimator = new ValueAnimator();
    private VisibilityListener mVisibilityListener;
    private boolean mIsDozing = false;
    private boolean mHaveAccurateLightness = false;
    private float mMedianLightness;
    private float mInvocationProgress = 0;

    @Inject
    ScrimController(
            @Named(AssistantUIHintsModule.OVERLAY_UI_HOST_PARENT_VIEW_GROUP) ViewGroup parent,
            LightnessProvider lightnessProvider,
            TouchInsideHandler touchInsideHandler) {
        mScrimView = parent.findViewById(R.id.scrim);
        mScrimView.setBackgroundTintBlendMode(BlendMode.SRC_IN);
        mLightnessProvider = lightnessProvider;
        mScrimView.setOnClickListener(touchInsideHandler);
        mScrimView.setOnTouchListener(touchInsideHandler);
    }

    void setVisibilityListener(VisibilityListener listener) {
        mVisibilityListener = listener;
    }

    boolean isVisible() {
        return mScrimView.getVisibility() == View.VISIBLE;
    }

    @Nullable
    SurfaceControl getSurfaceControllerHandle() {
        ViewRootImpl viewRootImpl = mScrimView.getViewRootImpl();
        return viewRootImpl == null ? null : viewRootImpl.getSurfaceControl();
    }

    Optional<Region> getTouchableRegion() {
        if (mScrimView.getVisibility() != View.VISIBLE) {
            return Optional.empty();
        }

        Rect bounds = new Rect();
        mScrimView.getHitRect(bounds);
        bounds.top =
                bounds.bottom
                        - mScrimView
                                .getResources()
                                .getDimensionPixelSize(R.dimen.scrim_touchable_height);
        return Optional.of(new Region(bounds));
    }

    void setInvocationProgress(float progress) {
        float constrainedProgress = MathUtils.constrain(progress, 0, 1);
        if (mInvocationProgress == constrainedProgress) {
            return;
        }

        mInvocationProgress = constrainedProgress;
        refresh();
    }

    void onLightnessUpdate(float medianLightness) {
        mHaveAccurateLightness = true;
        mMedianLightness = medianLightness;
        refresh();
    }

    void onLightnessInvalidated() {
        mHaveAccurateLightness = false;
        refresh();
    }

    void setIsDozing(boolean isDozing) {
        mIsDozing = isDozing;
        refresh();
    }

    private void refresh() {
        if (!mHaveAccurateLightness || mIsDozing) {
            setRelativeAlpha(0, false);
        } else if (mInvocationProgress > 0) {
            setRelativeAlpha(Math.min(1, mInvocationProgress), false);
        } else {
            setRelativeAlpha(0, true);
        }
    }

    private void setRelativeAlpha(float relativeAlpha, boolean animate) {
        if (!mHaveAccurateLightness && relativeAlpha > 0) {
            return;
        }
        if (relativeAlpha < 0 || relativeAlpha > 1) {
            Log.e(TAG, "Got unexpected alpha: " + relativeAlpha + ", ignoring");
            return;
        }

        if (mAlphaAnimator.isRunning()) {
            mAlphaAnimator.cancel();
        }

        if (relativeAlpha > 0) {
            if (mScrimView.getVisibility() != View.VISIBLE) {
                mScrimView.setBackgroundTintList(
                        ColorStateList.valueOf(
                                mMedianLightness <= DARK_LIGHTNESS_THRESHOLD
                                        ? DarkIconDispatcher.DEFAULT_INVERSE_ICON_TINT
                                        : Color.WHITE));
                setVisibility(View.VISIBLE);
            }
            if (animate) {
                mAlphaAnimator = createRelativeAlphaAnimator(relativeAlpha);
                mAlphaAnimator.start();
            } else {
                mScrimView.setAlpha(relativeAlpha);
            }
        } else if (animate) {
            mAlphaAnimator = createRelativeAlphaAnimator(relativeAlpha);
            mAlphaAnimator.addListener(
                    new AnimatorListenerAdapter() {
                        private boolean mCancelled = false;

                        @Override
                        public void onAnimationCancel(Animator animation) {
                            super.onAnimationCancel(animation);
                            mCancelled = true;
                        }

                        @Override
                        public void onAnimationEnd(Animator animation) {
                            super.onAnimationEnd(animation);
                            if (!mCancelled) {
                                setVisibility(View.GONE);
                            }
                        }
                    });
            mAlphaAnimator.start();
        } else {
            mScrimView.setAlpha(0);
            setVisibility(View.GONE);
        }
    }

    private ValueAnimator createRelativeAlphaAnimator(float relativeAlpha) {
        ValueAnimator animator =
                ValueAnimator.ofFloat(mScrimView.getAlpha(), relativeAlpha)
                        .setDuration(
                                (long)
                                        (Math.abs(relativeAlpha - mScrimView.getAlpha())
                                                * ALPHA_ANIMATION_DURATION_MS));
        animator.setInterpolator(ALPHA_INTERPOLATOR);
        animator.addUpdateListener(
                animation -> mScrimView.setAlpha((float) animation.getAnimatedValue()));
        return animator;
    }

    private void setVisibility(int visibility) {
        if (visibility == mScrimView.getVisibility()) {
            return;
        }

        mScrimView.setVisibility(visibility);
        if (mVisibilityListener != null) {
            mVisibilityListener.onVisibilityChanged(visibility);
        }
        mLightnessProvider.setMuted(visibility == View.VISIBLE);
        mScrimView.setBackground(
                visibility == View.VISIBLE
                        ? mScrimView.getContext().getDrawable(R.drawable.scrim_strip)
                        : null);
        if (visibility != View.VISIBLE) {
            refresh();
        }
    }
}
