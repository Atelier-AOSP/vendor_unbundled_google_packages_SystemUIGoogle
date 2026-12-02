/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.util.ArraySet;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import com.android.app.animation.Interpolators;

import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.ArrayList;

/** Opa dots shown on the lockscreen while an Active Edge squeeze progresses. */
public class LockscreenOpaLayout extends FrameLayout implements FeedbackEffect {
    private static final int GESTURE_STATE_NONE = 0;
    private static final int GESTURE_STATE_LINE = 1;
    private static final int GESTURE_STATE_COLLAPSE = 2;
    private static final int GESTURE_STATE_CANNED = 3;
    private static final int GESTURE_STATE_RETRACT = 4;

    private static final int GESTURE_DURATION = 533;
    private static final int CANNED_ANIMATION_DURATION = 167;
    private static final int CANNED_ANIMATION_DURATION_RY = 83;
    private static final int CANNED_ANIMATION_DELAY_RY = 17;
    private static final int LINE_ANIMATION_DURATION = 366;
    private static final int DOTS_ALPHA_DURATION = 50;
    private static final int DOTS_ALPHA_DELAY_RY = 130;
    private static final int DOTS_ALPHA_DELAY_BG = 113;
    private static final int RETRACT_ANIMATION_DURATION = 190;
    private static final int COLLAPSE_ANIMATION_DURATION_RY = 133;
    private static final int COLLAPSE_ANIMATION_DURATION_BG = 150;

    private final Interpolator INTERPOLATOR_5_100 = new PathInterpolator(1f, 0f, 0.95f, 1f);
    private final ArraySet<Animator> mCurrentAnimators = new ArraySet<>();
    private final ArrayList<View> mAnimatedViews = new ArrayList<>();

    private int mGestureState = GESTURE_STATE_NONE;
    private Resources mResources;
    private View mRed;
    private View mBlue;
    private View mGreen;
    private View mYellow;
    private AnimatorSet mGestureAnimatorSet;
    private AnimatorSet mCannedAnimatorSet;
    private AnimatorSet mLineAnimatorSet;

    public LockscreenOpaLayout(Context context) {
        super(context);
    }

    public LockscreenOpaLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public LockscreenOpaLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public LockscreenOpaLayout(
            Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mResources = getResources();
        mBlue = findViewById(com.android.systemui.res.R.id.blue);
        mRed = findViewById(com.android.systemui.res.R.id.red);
        mYellow = findViewById(com.android.systemui.res.R.id.yellow);
        mGreen = findViewById(com.android.systemui.res.R.id.green);
        mAnimatedViews.add(mBlue);
        mAnimatedViews.add(mRed);
        mAnimatedViews.add(mYellow);
        mAnimatedViews.add(mGreen);
    }

    @Override
    public void onProgress(float progress, int type) {
        if (mGestureState == GESTURE_STATE_COLLAPSE) {
            return;
        }
        if (mGestureState == GESTURE_STATE_RETRACT) {
            endCurrentAnimation();
            mGestureState = GESTURE_STATE_NONE;
        }
        if (progress == 0) {
            mGestureState = GESTURE_STATE_NONE;
            return;
        }

        long playTime =
                Math.max(0, (long) (progress * GESTURE_DURATION) - CANNED_ANIMATION_DURATION);
        switch (mGestureState) {
            case GESTURE_STATE_NONE:
                startCannedAnimation();
                break;
            case GESTURE_STATE_LINE:
                mGestureAnimatorSet.setCurrentPlayTime(playTime);
                break;
            case GESTURE_STATE_CANNED:
                if (playTime >= CANNED_ANIMATION_DURATION) {
                    mGestureAnimatorSet.end();
                    if (mGestureState == GESTURE_STATE_LINE) {
                        mGestureAnimatorSet.setCurrentPlayTime(playTime);
                    }
                }
                break;
        }
    }

    @Override
    public void onRelease() {
        if (mGestureState == GESTURE_STATE_COLLAPSE || mGestureState == GESTURE_STATE_RETRACT) {
            return;
        }

        if (mGestureState == GESTURE_STATE_CANNED) {
            if (mGestureAnimatorSet.isRunning()) {
                mGestureAnimatorSet.removeAllListeners();
                mGestureAnimatorSet.addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                startRetractAnimation();
                            }
                        });
            } else {
                mGestureState = GESTURE_STATE_RETRACT;
                startRetractAnimation();
            }
        } else if (mGestureState == GESTURE_STATE_LINE) {
            startRetractAnimation();
        }
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        if (mGestureState == GESTURE_STATE_RETRACT || mGestureState == GESTURE_STATE_COLLAPSE) {
            return;
        }

        if (mGestureState == GESTURE_STATE_CANNED) {
            mGestureState = GESTURE_STATE_COLLAPSE;
            mGestureAnimatorSet.removeAllListeners();
            mGestureAnimatorSet.addListener(
                    new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            mGestureAnimatorSet = getLineAnimatorSet();
                            mGestureAnimatorSet.removeAllListeners();
                            mGestureAnimatorSet.addListener(
                                    new AnimatorListenerAdapter() {
                                        @Override
                                        public void onAnimationEnd(Animator animation) {
                                            startCollapseAnimation();
                                        }
                                    });
                            mGestureAnimatorSet.end();
                        }
                    });
            return;
        }

        if (mGestureAnimatorSet != null) {
            mGestureState = GESTURE_STATE_COLLAPSE;
            mGestureAnimatorSet.removeAllListeners();
            mGestureAnimatorSet.addListener(
                    new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            startCollapseAnimation();
                        }
                    });
            if (!mGestureAnimatorSet.isStarted()) {
                mGestureAnimatorSet.start();
            }
        }
    }

    private void startCannedAnimation() {
        if (!isAttachedToWindow()) {
            skipToStartingValue();
            return;
        }

        skipToStartingValue();
        mGestureState = GESTURE_STATE_CANNED;
        mGestureAnimatorSet = getCannedAnimatorSet();
        mGestureAnimatorSet.addListener(
                new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        mGestureState = GESTURE_STATE_LINE;
                        mGestureAnimatorSet = getLineAnimatorSet();
                        mGestureAnimatorSet.setCurrentPlayTime(0);
                    }
                });
        mGestureAnimatorSet.start();
    }

    private void startRetractAnimation() {
        if (!isAttachedToWindow()) {
            skipToStartingValue();
            return;
        }

        if (mGestureAnimatorSet != null) {
            mGestureAnimatorSet.removeAllListeners();
            mGestureAnimatorSet.cancel();
        }
        mCurrentAnimators.clear();
        mCurrentAnimators.addAll(getRetractAnimatorSet());
        startAll(mCurrentAnimators);
        mGestureState = GESTURE_STATE_RETRACT;
    }

    private void startCollapseAnimation() {
        if (!isAttachedToWindow()) {
            skipToStartingValue();
            return;
        }

        mCurrentAnimators.clear();
        mCurrentAnimators.addAll(getCollapseAnimatorSet());
        startAll(mCurrentAnimators);
        mGestureState = GESTURE_STATE_COLLAPSE;
    }

    private AnimatorSet getCannedAnimatorSet() {
        if (mCannedAnimatorSet != null) {
            mCannedAnimatorSet.removeAllListeners();
            mCannedAnimatorSet.cancel();
            return mCannedAnimatorSet;
        }

        mCannedAnimatorSet = new AnimatorSet();
        float cannedRy = mResources.getDimensionPixelOffset(R.dimen.opa_lockscreen_canned_ry);
        float cannedBg = mResources.getDimensionPixelOffset(R.dimen.opa_lockscreen_canned_bg);
        ObjectAnimator redAnimator =
                OpaUtils.getTranslationObjectAnimatorX(
                        mRed,
                        OpaUtils.INTERPOLATOR_40_40,
                        -cannedRy,
                        mRed.getX(),
                        CANNED_ANIMATION_DURATION_RY);
        redAnimator.setStartDelay(CANNED_ANIMATION_DELAY_RY);
        ObjectAnimator yellowAnimator =
                OpaUtils.getTranslationObjectAnimatorX(
                        mYellow,
                        OpaUtils.INTERPOLATOR_40_40,
                        cannedRy,
                        mYellow.getX(),
                        CANNED_ANIMATION_DURATION_RY);
        yellowAnimator.setStartDelay(CANNED_ANIMATION_DELAY_RY);
        mCannedAnimatorSet
                .play(redAnimator)
                .with(yellowAnimator)
                .with(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mBlue,
                                OpaUtils.INTERPOLATOR_40_40,
                                -cannedBg,
                                mBlue.getX(),
                                CANNED_ANIMATION_DURATION))
                .with(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mGreen,
                                OpaUtils.INTERPOLATOR_40_40,
                                cannedBg,
                                mGreen.getX(),
                                CANNED_ANIMATION_DURATION))
                .with(getDotAlphaAnimator(mRed, DOTS_ALPHA_DELAY_RY))
                .with(getDotAlphaAnimator(mYellow, DOTS_ALPHA_DELAY_RY))
                .with(getDotAlphaAnimator(mBlue, DOTS_ALPHA_DELAY_BG))
                .with(getDotAlphaAnimator(mGreen, DOTS_ALPHA_DELAY_BG));
        return mCannedAnimatorSet;
    }

    private AnimatorSet getLineAnimatorSet() {
        if (mLineAnimatorSet != null) {
            mLineAnimatorSet.removeAllListeners();
            mLineAnimatorSet.cancel();
            return mLineAnimatorSet;
        }

        mLineAnimatorSet = new AnimatorSet();
        float translationRy =
                mResources.getDimensionPixelOffset(R.dimen.opa_lockscreen_translation_ry);
        float translationBg =
                mResources.getDimensionPixelOffset(R.dimen.opa_lockscreen_translation_bg);
        mLineAnimatorSet
                .play(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mRed,
                                INTERPOLATOR_5_100,
                                -translationRy,
                                mRed.getX(),
                                LINE_ANIMATION_DURATION))
                .with(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mYellow,
                                INTERPOLATOR_5_100,
                                translationRy,
                                mYellow.getX(),
                                LINE_ANIMATION_DURATION))
                .with(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mGreen,
                                INTERPOLATOR_5_100,
                                translationBg,
                                mGreen.getX(),
                                LINE_ANIMATION_DURATION))
                .with(
                        OpaUtils.getTranslationObjectAnimatorX(
                                mBlue,
                                INTERPOLATOR_5_100,
                                -translationBg,
                                mBlue.getX(),
                                LINE_ANIMATION_DURATION));
        return mLineAnimatorSet;
    }

    private ArraySet<Animator> getRetractAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        animators.add(getTranslationResetAnimator(mRed, RETRACT_ANIMATION_DURATION));
        animators.add(getTranslationResetAnimator(mBlue, RETRACT_ANIMATION_DURATION));
        animators.add(getTranslationResetAnimator(mGreen, RETRACT_ANIMATION_DURATION));
        animators.add(getTranslationResetAnimator(mYellow, RETRACT_ANIMATION_DURATION));
        OpaUtils.getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                mCurrentAnimators.clear();
                                skipToStartingValue();
                                mGestureState = GESTURE_STATE_NONE;
                                mGestureAnimatorSet = null;
                            }
                        });
        return animators;
    }

    private ArraySet<Animator> getCollapseAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        animators.add(getTranslationResetAnimator(mRed, COLLAPSE_ANIMATION_DURATION_RY));
        animators.add(getTranslationResetAnimator(mBlue, COLLAPSE_ANIMATION_DURATION_BG));
        animators.add(getTranslationResetAnimator(mYellow, COLLAPSE_ANIMATION_DURATION_RY));
        animators.add(getTranslationResetAnimator(mGreen, COLLAPSE_ANIMATION_DURATION_BG));
        OpaUtils.getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                mCurrentAnimators.clear();
                                mGestureAnimatorSet = null;
                                mGestureState = GESTURE_STATE_NONE;
                                skipToStartingValue();
                            }
                        });
        return animators;
    }

    private void startAll(ArraySet<Animator> animators) {
        for (int i = animators.size() - 1; i >= 0; i--) {
            animators.valueAt(i).start();
        }
    }

    private void endCurrentAnimation() {
        if (!mCurrentAnimators.isEmpty()) {
            for (int i = mCurrentAnimators.size() - 1; i >= 0; i--) {
                Animator animator = mCurrentAnimators.valueAt(i);
                animator.removeAllListeners();
                animator.end();
            }
            mCurrentAnimators.clear();
        }
    }

    private void skipToStartingValue() {
        int size = mAnimatedViews.size();
        for (int i = 0; i < size; i++) {
            View v = mAnimatedViews.get(i);
            v.setAlpha(0);
            v.setTranslationX(0);
        }
    }

    private static Animator getTranslationResetAnimator(View v, int duration) {
        return OpaUtils.getTranslationAnimatorX(v, OpaUtils.INTERPOLATOR_40_OUT, duration);
    }

    private static ObjectAnimator getDotAlphaAnimator(View v, int startDelay) {
        return OpaUtils.getAlphaObjectAnimator(
                v, 1, DOTS_ALPHA_DURATION, startDelay, Interpolators.LINEAR);
    }
}
