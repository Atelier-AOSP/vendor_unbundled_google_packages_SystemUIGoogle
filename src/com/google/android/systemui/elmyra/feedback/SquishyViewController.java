/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;
import android.util.TypedValue;
import android.view.IRotationWatcher;
import android.view.IWindowManager;
import android.view.Surface;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.ArrayList;
import java.util.List;

/** Squeezes the navigation bar buttons towards the center as the gesture progresses. */
public final class SquishyViewController implements FeedbackEffect {
    private static final String TAG = "SquishyViewController";
    private static final Interpolator SQUISH_TRANSLATION_MAP =
            new PathInterpolator(0.4f, 0f, 0.6f, 1f);
    private static final float SQUISH_TRANSLATION_MAX_DP = 8f;
    private static final float SPRINGBACK_THRESHOLD = -0.1f;
    private static final long SPRINGBACK_DURATION_MS = 250;
    private static final long SPRINGBACK_START_DELAY_MS = 50;
    private static final float SPRINGBACK_BOUNCE_PER_DP = 3.1f;

    private final List<View> mLeftViews = new ArrayList<>();
    private final List<View> mRightViews = new ArrayList<>();
    private final float mSquishTranslationMax;
    private AnimatorSet mAnimatorSet;
    private float mLastPressure;
    private float mPressure;
    private int mScreenRotation;

    private final IRotationWatcher mRotationWatcher =
            new IRotationWatcher.Stub() {
                @Override
                public void onRotationChanged(int rotation) {
                    mScreenRotation = rotation;
                }
            };

    private static class SpringInterpolator implements Interpolator {
        private static final float DECAY = 0.31f;

        private final float mBounce;

        SpringInterpolator(float bounce) {
            mBounce = bounce;
        }

        @Override
        public float getInterpolation(float t) {
            return (float) (-(Math.cos(t * mBounce) * Math.exp(-(t / DECAY))) + 1);
        }
    }

    public SquishyViewController(Context context) {
        mSquishTranslationMax =
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        SQUISH_TRANSLATION_MAX_DP,
                        context.getResources().getDisplayMetrics());
        try {
            mScreenRotation =
                    IWindowManager.Stub.asInterface(
                                    ServiceManager.getService(Context.WINDOW_SERVICE))
                            .watchRotation(mRotationWatcher, context.getDisplay().getDisplayId());
        } catch (RemoteException e) {
            Log.e(TAG, "Couldn't get screen rotation or set watcher", e);
            mScreenRotation = Surface.ROTATION_0;
        }
    }

    public void clearViews() {
        translateViews(0);
        mLeftViews.clear();
        mRightViews.clear();
    }

    public void addLeftView(View view) {
        mLeftViews.add(view);
    }

    public void addRightView(View view) {
        mRightViews.add(view);
    }

    /** Returns whether every view is still attached; clears them otherwise. */
    public boolean isAttachedToWindow() {
        for (int i = 0; i < mLeftViews.size(); i++) {
            if (!mLeftViews.get(i).isAttachedToWindow()) {
                clearViews();
                return false;
            }
        }
        for (int i = 0; i < mRightViews.size(); i++) {
            if (!mRightViews.get(i).isAttachedToWindow()) {
                clearViews();
                return false;
            }
        }
        return true;
    }

    @Override
    public void onProgress(float progress, int stage) {
        float pressure = Math.min(progress, 1f);
        mPressure = pressure;
        if (mAnimatorSet == null || !mAnimatorSet.isRunning()) {
            if (pressure - mLastPressure < SPRINGBACK_THRESHOLD) {
                AnimatorSet animatorSet = new AnimatorSet();
                for (int i = 0; i < mLeftViews.size(); i++) {
                    animatorSet.play(createSpringbackAnimatorSet(mLeftViews.get(i)));
                }
                for (int i = 0; i < mRightViews.size(); i++) {
                    animatorSet.play(createSpringbackAnimatorSet(mRightViews.get(i)));
                }
                mAnimatorSet = animatorSet;
                mAnimatorSet.start();
            } else {
                translateViews(
                        SQUISH_TRANSLATION_MAP.getInterpolation(mPressure) * mSquishTranslationMax);
            }
        }
        mLastPressure = mPressure;
    }

    @Override
    public void onRelease() {
        onProgress(0, GestureSensor.STAGE_NONE);
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        onProgress(0, GestureSensor.STAGE_NONE);
    }

    private static AnimatorSet createSpringbackAnimatorSet(View view) {
        ObjectAnimator translationX =
                ObjectAnimator.ofFloat(view, View.TRANSLATION_X, view.getTranslationX(), 0f);
        ObjectAnimator translationY =
                ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, view.getTranslationY(), 0f);
        translationX.setDuration(SPRINGBACK_DURATION_MS);
        translationY.setDuration(SPRINGBACK_DURATION_MS);
        float bounce =
                Math.max(
                                Math.abs(view.getTranslationX()) / SQUISH_TRANSLATION_MAX_DP,
                                Math.abs(view.getTranslationY()) / SQUISH_TRANSLATION_MAX_DP)
                        * SPRINGBACK_BOUNCE_PER_DP;
        translationX.setInterpolator(new SpringInterpolator(bounce));
        translationY.setInterpolator(new SpringInterpolator(bounce));
        AnimatorSet animatorSet = new AnimatorSet();
        animatorSet.playTogether(translationX, translationY);
        animatorSet.setStartDelay(SPRINGBACK_START_DELAY_MS);
        return animatorSet;
    }

    private void translateViews(float translation) {
        for (int i = 0; i < mLeftViews.size(); i++) {
            setViewTranslation(mLeftViews.get(i), translation);
        }
        for (int i = 0; i < mRightViews.size(); i++) {
            setViewTranslation(mRightViews.get(i), -translation);
        }
    }

    private void setViewTranslation(View view, float translation) {
        if (!view.isAttachedToWindow()) {
            return;
        }
        if (view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) {
            translation *= -1;
        }
        switch (mScreenRotation) {
            case Surface.ROTATION_0:
            case Surface.ROTATION_180:
                view.setTranslationX(translation);
                view.setTranslationY(0);
                break;
            case Surface.ROTATION_90:
                view.setTranslationX(0);
                view.setTranslationY(-translation);
                break;
            case Surface.ROTATION_270:
                view.setTranslationX(0);
                view.setTranslationY(translation);
                break;
            default:
                break;
        }
    }
}
