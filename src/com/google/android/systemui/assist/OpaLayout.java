/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.os.Trace;
import android.util.ArraySet;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Property;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import com.android.app.animation.Interpolators;
import com.android.internal.app.AssistUtils;
import com.android.systemui.Dependency;
import com.android.systemui.LauncherProxyService;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.navigationbar.views.buttons.ButtonInterface;
import com.android.systemui.navigationbar.views.buttons.KeyButtonDrawable;
import com.android.systemui.navigationbar.views.buttons.KeyButtonView;
import com.android.systemui.shared.system.QuickStepContract;

import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.ArrayList;

/** The navigation bar home button that animates the Opa dots on touch and on Active Edge. */
public class OpaLayout extends FrameLayout implements ButtonInterface, FeedbackEffect {
    private static final String TAG = "OpaLayout";

    private static final int ANIMATION_STATE_NONE = 0;
    private static final int ANIMATION_STATE_DIAMOND = 1;
    private static final int ANIMATION_STATE_RETRACT = 2;
    private static final int ANIMATION_STATE_OTHER = 3;

    private static final int GESTURE_STATE_NONE = 0;
    private static final int GESTURE_STATE_IN_PROGRESS = 1;
    private static final int GESTURE_STATE_RESOLVED = 2;

    private static final int MIN_DIAMOND_DURATION = 100;
    private static final int RETRACT_DELAY = 200;
    private static final int DIAMOND_ANIMATION_DURATION = 200;
    private static final int HALO_ANIMATION_DURATION = 100;
    private static final int RETRACT_ANIMATION_DURATION = 190;
    private static final int LINE_ANIMATION_DURATION_Y = 225;
    private static final int LINE_ANIMATION_DURATION_X = 133;
    private static final int HOME_RESIZE_DURATION = 83;
    private static final int COLLAPSE_ANIMATION_DURATION_RY = 133;
    private static final int COLLAPSE_ANIMATION_DURATION_BG = 150;
    private static final int DOTS_RESIZE_DURATION = 200;
    private static final int HOME_REAPPEAR_ANIMATION_OFFSET = 33;
    private static final int HOME_REAPPEAR_DURATION = 150;

    private static final int GESTURE_HOME_SCALE_DURATION = 100;
    private static final int GESTURE_HOME_SCALE_DELAY = 50;
    private static final int GESTURE_DOTS_ALPHA_DURATION = 50;
    private static final int GESTURE_ALPHA_DELAY_RY = 130;
    private static final int GESTURE_ALPHA_DELAY_BG = 113;
    private static final int GESTURE_TRANSLATION_DURATION = 350;

    private static final float DIAMOND_DOTS_SCALE_FACTOR = 0.8f;
    private static final float DIAMOND_HOME_SCALE_FACTOR = 0.625f;
    private static final float HALO_SCALE_FACTOR = 0.47619048f;

    private final Interpolator HOME_DISAPPEAR_INTERPOLATOR =
            new PathInterpolator(0.65f, 0f, 1f, 1f);
    private final Interpolator mDiamondInterpolator = new PathInterpolator(0.2f, 0f, 0.2f, 1f);
    private final ArraySet<Animator> mCurrentAnimators = new ArraySet<>();
    private final ArrayList<View> mAnimatedViews = new ArrayList<>();

    private int mAnimationState = ANIMATION_STATE_NONE;
    private int mGestureState = GESTURE_STATE_NONE;

    private final Runnable mRetract =
            new Runnable() {
                @Override
                public void run() {
                    cancelCurrentAnimation("retract");
                    startRetractAnimation();
                }
            };

    private final LauncherProxyService.LauncherProxyListener mLauncherProxyListener =
            new LauncherProxyService.LauncherProxyListener() {
                @Override
                public void onConnectionChanged(boolean isConnected) {
                    updateOpaLayout();
                }
            };

    private final Runnable mDiamondAnimation =
            () -> {
                if (mCurrentAnimators.isEmpty()) {
                    startDiamondAnimation();
                }
            };

    private Resources mResources;
    private LauncherProxyService mLauncherProxyService;
    private KeyButtonView mHome;
    private View mRed;
    private View mBlue;
    private View mGreen;
    private View mYellow;
    private ImageView mWhite;
    private ImageView mWhiteCutout;
    private ImageView mHalo;
    private View mTop;
    private View mBottom;
    private View mLeft;
    private View mRight;
    private int mHomeDiameter;
    private AnimatorSet mGestureAnimatorSet;
    private AnimatorSet mGestureLineSet;
    private long mGestureAnimationSetDuration;
    private boolean mIsVertical;
    private boolean mIsPressed;
    private boolean mDiamondAnimationDelayed;
    private boolean mOpaEnabled;
    private boolean mOpaEnabledNeedsUpdate;
    private boolean mWindowVisible;
    private long mStartTime;
    private int mTouchDownX;
    private int mTouchDownY;

    public OpaLayout(Context context) {
        this(context, null);
    }

    public OpaLayout(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OpaLayout(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public OpaLayout(
            Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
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
        mWhite = findViewById(com.android.systemui.res.R.id.white);
        mWhiteCutout = findViewById(com.android.systemui.res.R.id.white_cutout);
        mHalo = findViewById(com.android.systemui.res.R.id.halo);
        mHome = findViewById(com.android.systemui.res.R.id.home_button);

        Context lightContext =
                new ContextThemeWrapper(
                        getContext(), com.android.systemui.res.R.style.DualToneLightTheme);
        Context darkContext =
                new ContextThemeWrapper(
                        getContext(), com.android.systemui.res.R.style.DualToneDarkTheme);
        mHalo.setImageDrawable(
                KeyButtonDrawable.create(
                        lightContext,
                        darkContext,
                        R.drawable.halo,
                        true /* hasShadow */,
                        null /* ovalBackgroundColor */));
        mHomeDiameter = mResources.getDimensionPixelSize(R.dimen.opa_disabled_home_diameter);

        Paint cutoutPaint = new Paint();
        cutoutPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        mWhiteCutout.setLayerType(LAYER_TYPE_HARDWARE, cutoutPaint);

        mAnimatedViews.add(mBlue);
        mAnimatedViews.add(mRed);
        mAnimatedViews.add(mYellow);
        mAnimatedViews.add(mGreen);
        mAnimatedViews.add(mWhite);
        mAnimatedViews.add(mWhiteCutout);
        mAnimatedViews.add(mHalo);

        mLauncherProxyService = Dependency.get(LauncherProxyService.class);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mLauncherProxyService.addCallback(mLauncherProxyListener);
        mOpaEnabledNeedsUpdate = true;
        post(this::getOpaEnabled);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mLauncherProxyService.removeCallback(mLauncherProxyListener);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateOpaLayout();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        mWindowVisible = visibility == VISIBLE;
        if (visibility == VISIBLE) {
            updateOpaLayout();
        } else {
            cancelCurrentAnimation("winVis=" + visibility);
            skipToStartingValue();
        }
    }

    @Override
    public void setOnLongClickListener(@Nullable View.OnLongClickListener l) {
        if (l == null) {
            mHome.setLongClickable(false);
            return;
        }

        mHome.setLongClickable(true);
        mHome.setOnLongClickListener(v -> l.onLongClick(mHome));
    }

    @Override
    public void setOnTouchListener(View.OnTouchListener l) {
        mHome.setOnTouchListener(l);
    }

    @Override
    public void setAccessibilityDelegate(View.AccessibilityDelegate delegate) {
        super.setAccessibilityDelegate(delegate);
        mHome.setAccessibilityDelegate(delegate);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        AssistManager assistManager = Dependency.get(AssistManager.class);
        if (!getOpaEnabled()
                || !ValueAnimator.areAnimatorsEnabled()
                || assistManager.shouldOverrideAssist(
                        AssistUtils.INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS)
                || mGestureState != GESTURE_STATE_NONE) {
            return false;
        }

        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                mTouchDownX = (int) ev.getRawX();
                mTouchDownY = (int) ev.getRawY();
                boolean startDiamond = false;
                if (mCurrentAnimators.isEmpty()) {
                    startDiamond = true;
                } else if (mAnimationState == ANIMATION_STATE_RETRACT) {
                    endCurrentAnimation("touchDown");
                    startDiamond = true;
                }
                if (startDiamond) {
                    mStartTime = SystemClock.elapsedRealtime();
                    mIsPressed = true;
                    removeCallbacks(mDiamondAnimation);
                    removeCallbacks(mRetract);
                    mDiamondAnimationDelayed = false;
                    startDiamondAnimation();
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float slop = QuickStepContract.getQuickStepTouchSlopPx(getContext());
                if (Math.abs(ev.getRawX() - mTouchDownX) > slop
                        || Math.abs(ev.getRawY() - mTouchDownY) > slop) {
                    abortCurrentGesture();
                    return false;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mDiamondAnimationDelayed) {
                    if (mIsPressed) {
                        postDelayed(mRetract, RETRACT_DELAY);
                    }
                } else if (mAnimationState == ANIMATION_STATE_DIAMOND) {
                    long targetTime =
                            MIN_DIAMOND_DURATION - (SystemClock.elapsedRealtime() - mStartTime);
                    removeCallbacks(mRetract);
                    postDelayed(mRetract, targetTime);
                    removeCallbacks(mDiamondAnimation);
                    cancelLongPress();
                    return false;
                } else if (mIsPressed) {
                    mRetract.run();
                }
                mIsPressed = false;
                break;
        }
        return false;
    }

    @Override
    public void setImageDrawable(@Nullable Drawable drawable) {
        mWhite.setImageDrawable(drawable);
        mWhiteCutout.setImageDrawable(drawable);
    }

    @Override
    public void abortCurrentGesture() {
        if (Trace.isEnabled()) {
            Trace.instant(
                    Trace.TRACE_TAG_APP,
                    "OpaLayout.abortCurrentGesture: animState=" + mAnimationState);
        }
        mHome.abortCurrentGesture();
        mIsPressed = false;
        mDiamondAnimationDelayed = false;
        removeCallbacks(mDiamondAnimation);
        cancelLongPress();
        if (mAnimationState == ANIMATION_STATE_OTHER
                || mAnimationState == ANIMATION_STATE_DIAMOND) {
            mRetract.run();
        }
    }

    @Override
    public void setVertical(boolean vertical) {
        if (mIsVertical != vertical && mGestureAnimatorSet != null) {
            mGestureAnimatorSet.cancel();
            mGestureAnimatorSet = null;
            skipToStartingValue();
        }
        mIsVertical = vertical;
        mHome.setVertical(vertical);
        if (mIsVertical) {
            mTop = mGreen;
            mBottom = mBlue;
            mRight = mYellow;
            mLeft = mRed;
        } else {
            mTop = mRed;
            mBottom = mYellow;
            mLeft = mBlue;
            mRight = mGreen;
        }
    }

    @Override
    public void setDarkIntensity(float intensity) {
        if (mWhite.getDrawable() instanceof KeyButtonDrawable) {
            ((KeyButtonDrawable) mWhite.getDrawable()).setDarkIntensity(intensity);
        }
        ((KeyButtonDrawable) mHalo.getDrawable()).setDarkIntensity(intensity);
        mWhite.invalidate();
        mHalo.invalidate();
        mHome.setDarkIntensity(intensity);
    }

    // CP2A no longer calls this, so R8 removed it from stock; pass it on to the key like the
    // other KeyButtonView calls.
    @Override
    public void setDelayTouchFeedback(boolean shouldDelay) {
        mHome.setDelayTouchFeedback(shouldDelay);
    }

    @Override
    public void onProgress(float progress, int type) {
        if (mGestureState == GESTURE_STATE_RESOLVED || !allowAnimations()) {
            return;
        }
        if (mAnimationState == ANIMATION_STATE_RETRACT) {
            endCurrentAnimation("progress=" + progress);
        }
        if (mAnimationState != ANIMATION_STATE_NONE) {
            return;
        }

        if (mGestureAnimatorSet == null) {
            mGestureAnimatorSet = getGestureAnimatorSet();
            mGestureAnimationSetDuration = mGestureAnimatorSet.getTotalDuration();
        }
        mGestureAnimatorSet.setCurrentPlayTime(
                (long) ((mGestureAnimationSetDuration - 1) * progress));
        mGestureState = progress == 0 ? GESTURE_STATE_NONE : GESTURE_STATE_IN_PROGRESS;
    }

    @Override
    public void onRelease() {
        if (mAnimationState == ANIMATION_STATE_NONE && mGestureState == GESTURE_STATE_IN_PROGRESS) {
            if (mGestureAnimatorSet != null) {
                mGestureAnimatorSet.cancel();
            }
            mGestureState = GESTURE_STATE_NONE;
            startRetractAnimation();
        }
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        if (mAnimationState != ANIMATION_STATE_NONE) {
            return;
        }

        if (mGestureState == GESTURE_STATE_IN_PROGRESS
                && mGestureAnimatorSet != null
                && !mGestureAnimatorSet.isStarted()) {
            mGestureAnimatorSet.start();
            mGestureState = GESTURE_STATE_RESOLVED;
        } else {
            skipToStartingValue();
        }
    }

    /** Turns the Opa animation on or off; called through {@link OpaEnabledDispatcher}. */
    public void setOpaEnabled(boolean enabled) {
        Log.i(TAG, "Setting opa enabled to " + enabled);
        mOpaEnabled = enabled;
        mOpaEnabledNeedsUpdate = false;
        updateOpaLayout();
    }

    /** Updates the halo and home icon for the Opa and swipe-up states. */
    public void updateOpaLayout() {
        boolean showSwipeUpUi = mLauncherProxyService.shouldShowSwipeUpUI();
        boolean haloShown = mOpaEnabled && !showSwipeUpUi;
        mHalo.setVisibility(haloShown ? VISIBLE : INVISIBLE);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mHalo.getLayoutParams();
        boolean useHomeDiameter = !haloShown && !showSwipeUpUi;
        int size = useHomeDiameter ? mHomeDiameter : LayoutParams.MATCH_PARENT;
        lp.width = size;
        lp.height = size;
        mWhite.setLayoutParams(lp);
        mWhiteCutout.setLayoutParams(lp);
        ImageView.ScaleType scaleType =
                useHomeDiameter ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER;
        mWhite.setScaleType(scaleType);
        mWhiteCutout.setScaleType(scaleType);
    }

    private boolean getOpaEnabled() {
        if (mOpaEnabledNeedsUpdate) {
            ((AssistManagerGoogle) Dependency.get(AssistManager.class)).dispatchOpaEnabledState();
            if (mOpaEnabledNeedsUpdate) {
                Log.w(TAG, "mOpaEnabledNeedsUpdate not cleared by AssistManagerGoogle!");
            }
        }
        return mOpaEnabled;
    }

    private boolean allowAnimations() {
        return isAttachedToWindow() && mWindowVisible;
    }

    private void startAll(ArraySet<Animator> animators) {
        for (int i = animators.size() - 1; i >= 0; i--) {
            animators.valueAt(i).start();
        }
        for (int i = mAnimatedViews.size() - 1; i >= 0; i--) {
            mAnimatedViews.get(i).invalidate();
        }
    }

    private void startDiamondAnimation() {
        if (!allowAnimations()) {
            skipToStartingValue();
            return;
        }

        mCurrentAnimators.clear();
        setDotsVisible();
        mCurrentAnimators.addAll(getDiamondAnimatorSet());
        mAnimationState = ANIMATION_STATE_DIAMOND;
        startAll(mCurrentAnimators);
    }

    private void startRetractAnimation() {
        if (!allowAnimations()) {
            skipToStartingValue();
            return;
        }

        mCurrentAnimators.clear();
        mCurrentAnimators.addAll(getRetractAnimatorSet());
        mAnimationState = ANIMATION_STATE_RETRACT;
        startAll(mCurrentAnimators);
    }

    private void startLineAnimation() {
        if (!allowAnimations()) {
            skipToStartingValue();
            return;
        }

        mCurrentAnimators.clear();
        mCurrentAnimators.addAll(getLineAnimatorSet());
        mAnimationState = ANIMATION_STATE_OTHER;
        startAll(mCurrentAnimators);
    }

    private void startCollapseAnimation() {
        if (!allowAnimations()) {
            skipToStartingValue();
            return;
        }

        mCurrentAnimators.clear();
        mCurrentAnimators.addAll(getCollapseAnimatorSet());
        mAnimationState = ANIMATION_STATE_OTHER;
        startAll(mCurrentAnimators);
    }

    private ArraySet<Animator> getDiamondAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        float diamondTranslation = getDiamondTranslation();
        animators.add(
                getPropertyAnimator(
                        mTop,
                        View.Y,
                        mTop.getY() - diamondTranslation,
                        DIAMOND_ANIMATION_DURATION,
                        mDiamondInterpolator));
        animators.add(getDiamondDotScaleAnimator(mTop, View.SCALE_X));
        animators.add(getDiamondDotScaleAnimator(mTop, View.SCALE_Y));
        animators.add(
                getPropertyAnimator(
                        mBottom,
                        View.Y,
                        mBottom.getY() + diamondTranslation,
                        DIAMOND_ANIMATION_DURATION,
                        mDiamondInterpolator));
        animators.add(getDiamondDotScaleAnimator(mBottom, View.SCALE_X));
        animators.add(getDiamondDotScaleAnimator(mBottom, View.SCALE_Y));
        animators.add(
                getPropertyAnimator(
                        mLeft,
                        View.X,
                        mLeft.getX() - diamondTranslation,
                        DIAMOND_ANIMATION_DURATION,
                        mDiamondInterpolator));
        animators.add(getDiamondDotScaleAnimator(mLeft, View.SCALE_X));
        animators.add(getDiamondDotScaleAnimator(mLeft, View.SCALE_Y));
        animators.add(
                getPropertyAnimator(
                        mRight,
                        View.X,
                        mRight.getX() + diamondTranslation,
                        DIAMOND_ANIMATION_DURATION,
                        mDiamondInterpolator));
        animators.add(getDiamondDotScaleAnimator(mRight, View.SCALE_X));
        animators.add(getDiamondDotScaleAnimator(mRight, View.SCALE_Y));
        animators.add(getDiamondHomeScaleAnimator(mWhite, View.SCALE_X));
        animators.add(getDiamondHomeScaleAnimator(mWhite, View.SCALE_Y));
        animators.add(getDiamondHomeScaleAnimator(mWhiteCutout, View.SCALE_X));
        animators.add(getDiamondHomeScaleAnimator(mWhiteCutout, View.SCALE_Y));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.SCALE_X,
                        HALO_SCALE_FACTOR,
                        HALO_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.SCALE_Y,
                        HALO_SCALE_FACTOR,
                        HALO_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.ALPHA,
                        0,
                        HALO_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationStart(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.start.diamond");
                            }

                            @Override
                            public void onAnimationCancel(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.cancel.diamond");
                                mCurrentAnimators.clear();
                            }

                            @Override
                            public void onAnimationEnd(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.end.diamond");
                                startLineAnimation();
                            }
                        });
        return animators;
    }

    private ArraySet<Animator> getRetractAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        addRetractDotAnimators(animators, mRed);
        addRetractDotAnimators(animators, mBlue);
        addRetractDotAnimators(animators, mGreen);
        addRetractDotAnimators(animators, mYellow);
        animators.add(getRetractAnimator(mWhite, View.SCALE_X, 1));
        animators.add(getRetractAnimator(mWhite, View.SCALE_Y, 1));
        animators.add(getRetractAnimator(mWhiteCutout, View.SCALE_X, 1));
        animators.add(getRetractAnimator(mWhiteCutout, View.SCALE_Y, 1));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.SCALE_X,
                        1,
                        RETRACT_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.SCALE_Y,
                        1,
                        RETRACT_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        animators.add(
                getPropertyAnimator(
                        mHalo,
                        View.ALPHA,
                        1,
                        RETRACT_ANIMATION_DURATION,
                        Interpolators.FAST_OUT_SLOW_IN));
        getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationStart(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.start.retract");
                            }

                            @Override
                            public void onAnimationCancel(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.cancel.retract");
                            }

                            @Override
                            public void onAnimationEnd(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.end.retract");
                                mCurrentAnimators.clear();
                                skipToStartingValue();
                            }
                        });
        return animators;
    }

    private ArraySet<Animator> getLineAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        float transRy = mResources.getDimensionPixelOffset(R.dimen.opa_line_x_trans_ry);
        float transBg = mResources.getDimensionPixelOffset(R.dimen.opa_line_x_trans_bg);
        float transY = mResources.getDimensionPixelOffset(R.dimen.opa_line_y_translation);
        if (mIsVertical) {
            animators.add(getLineAnimator(mRed, View.Y, mRed.getY() + transRy, true));
            animators.add(getLineAnimator(mRed, View.X, mRed.getX() + transY, false));
            animators.add(getLineAnimator(mBlue, View.Y, mBlue.getY() + transBg, true));
            animators.add(getLineAnimator(mYellow, View.Y, mYellow.getY() - transRy, true));
            animators.add(getLineAnimator(mYellow, View.X, mYellow.getX() - transY, false));
            animators.add(getLineAnimator(mGreen, View.Y, mGreen.getY() - transBg, true));
        } else {
            animators.add(getLineAnimator(mRed, View.X, mRed.getX() - transRy, true));
            animators.add(getLineAnimator(mRed, View.Y, mRed.getY() + transY, false));
            animators.add(getLineAnimator(mBlue, View.X, mBlue.getX() - transBg, true));
            animators.add(getLineAnimator(mYellow, View.X, mYellow.getX() + transRy, true));
            animators.add(getLineAnimator(mYellow, View.Y, mYellow.getY() - transY, false));
            animators.add(getLineAnimator(mGreen, View.X, mGreen.getX() + transBg, true));
        }
        animators.add(getHomeDisappearAnimator(mWhite, View.SCALE_X));
        animators.add(getHomeDisappearAnimator(mWhite, View.SCALE_Y));
        animators.add(getHomeDisappearAnimator(mWhiteCutout, View.SCALE_X));
        animators.add(getHomeDisappearAnimator(mWhiteCutout, View.SCALE_Y));
        animators.add(getHomeDisappearAnimator(mHalo, View.SCALE_X));
        animators.add(getHomeDisappearAnimator(mHalo, View.SCALE_Y));
        getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationStart(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.start.line");
                            }

                            @Override
                            public void onAnimationCancel(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.cancel.line");
                                mCurrentAnimators.clear();
                            }

                            @Override
                            public void onAnimationEnd(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.end.line");
                                startCollapseAnimation();
                            }
                        });
        return animators;
    }

    private ArraySet<Animator> getCollapseAnimatorSet() {
        ArraySet<Animator> animators = new ArraySet<>();
        addCollapseDotAnimators(animators, mRed, COLLAPSE_ANIMATION_DURATION_RY);
        addCollapseDotAnimators(animators, mBlue, COLLAPSE_ANIMATION_DURATION_BG);
        addCollapseDotAnimators(animators, mYellow, COLLAPSE_ANIMATION_DURATION_RY);
        addCollapseDotAnimators(animators, mGreen, COLLAPSE_ANIMATION_DURATION_BG);
        Animator homeScaleX = getHomeReappearAnimator(mWhite, View.SCALE_X);
        Animator homeScaleY = getHomeReappearAnimator(mWhite, View.SCALE_Y);
        Animator homeCutoutScaleX = getHomeReappearAnimator(mWhiteCutout, View.SCALE_X);
        Animator homeCutoutScaleY = getHomeReappearAnimator(mWhiteCutout, View.SCALE_Y);
        Animator haloScaleX = getHomeReappearAnimator(mHalo, View.SCALE_X);
        Animator haloScaleY = getHomeReappearAnimator(mHalo, View.SCALE_Y);
        Animator haloAlpha = getHomeReappearAnimator(mHalo, View.ALPHA);
        homeScaleX.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        homeScaleY.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        homeCutoutScaleX.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        homeCutoutScaleY.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        haloScaleX.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        haloScaleY.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        haloAlpha.setStartDelay(HOME_REAPPEAR_ANIMATION_OFFSET);
        animators.add(homeScaleX);
        animators.add(homeScaleY);
        animators.add(homeCutoutScaleX);
        animators.add(homeCutoutScaleY);
        animators.add(haloScaleX);
        animators.add(haloScaleY);
        animators.add(haloAlpha);
        getLongestAnim(animators)
                .addListener(
                        new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationStart(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.start.collapse");
                            }

                            @Override
                            public void onAnimationCancel(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.cancel.collapse");
                            }

                            @Override
                            public void onAnimationEnd(Animator animation) {
                                Trace.instant(Trace.TRACE_TAG_APP, "OpaLayout.end.collapse");
                                mCurrentAnimators.clear();
                                skipToStartingValue();
                            }
                        });
        return animators;
    }

    private AnimatorSet getGestureAnimatorSet() {
        if (mGestureLineSet != null) {
            mGestureLineSet.removeAllListeners();
            mGestureLineSet.cancel();
            return mGestureLineSet;
        }

        mGestureLineSet = new AnimatorSet();
        ObjectAnimator homeScale =
                OpaUtils.getScaleObjectAnimator(
                        mWhite, 0, GESTURE_HOME_SCALE_DURATION, OpaUtils.INTERPOLATOR_40_OUT);
        ObjectAnimator homeCutoutScale =
                OpaUtils.getScaleObjectAnimator(
                        mWhiteCutout, 0, GESTURE_HOME_SCALE_DURATION, OpaUtils.INTERPOLATOR_40_OUT);
        ObjectAnimator haloScale =
                OpaUtils.getScaleObjectAnimator(
                        mHalo, 0, GESTURE_HOME_SCALE_DURATION, OpaUtils.INTERPOLATOR_40_OUT);
        homeScale.setStartDelay(GESTURE_HOME_SCALE_DELAY);
        homeCutoutScale.setStartDelay(GESTURE_HOME_SCALE_DELAY);
        mGestureLineSet.play(homeScale).with(homeCutoutScale).with(haloScale);
        mGestureLineSet
                .play(getGestureDotScaleAnimator(mTop))
                .with(homeScale)
                .with(getGestureDotAlphaAnimator(mRed, GESTURE_ALPHA_DELAY_RY))
                .with(getGestureDotAlphaAnimator(mYellow, GESTURE_ALPHA_DELAY_RY))
                .with(getGestureDotAlphaAnimator(mBlue, GESTURE_ALPHA_DELAY_BG))
                .with(getGestureDotAlphaAnimator(mGreen, GESTURE_ALPHA_DELAY_BG))
                .with(getGestureDotScaleAnimator(mBottom))
                .with(getGestureDotScaleAnimator(mLeft))
                .with(getGestureDotScaleAnimator(mRight));

        float transRy = mResources.getDimensionPixelOffset(R.dimen.opa_line_x_trans_ry);
        float transBg = mResources.getDimensionPixelOffset(R.dimen.opa_line_x_trans_bg);
        float diamondTranslation = getDiamondTranslation();
        AnimatorListenerAdapter collapseOnEnd =
                new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        startCollapseAnimation();
                    }
                };
        if (mIsVertical) {
            ObjectAnimator redTranslation =
                    OpaUtils.getTranslationObjectAnimatorY(
                            mRed, OpaUtils.INTERPOLATOR_40_40, transRy, mRed.getY());
            redTranslation.addListener(collapseOnEnd);
            mGestureLineSet
                    .play(redTranslation)
                    .with(haloScale)
                    .with(
                            OpaUtils.getTranslationObjectAnimatorY(
                                    mBlue,
                                    OpaUtils.INTERPOLATOR_40_40,
                                    transBg,
                                    mBlue.getY() + diamondTranslation))
                    .with(
                            OpaUtils.getTranslationObjectAnimatorY(
                                    mYellow, OpaUtils.INTERPOLATOR_40_40, -transRy, mYellow.getY()))
                    .with(
                            OpaUtils.getTranslationObjectAnimatorY(
                                    mGreen,
                                    OpaUtils.INTERPOLATOR_40_40,
                                    -transBg,
                                    mGreen.getY() - diamondTranslation));
        } else {
            ObjectAnimator redTranslation =
                    OpaUtils.getTranslationObjectAnimatorX(
                            mRed,
                            OpaUtils.INTERPOLATOR_40_40,
                            -transRy,
                            mRed.getX(),
                            GESTURE_TRANSLATION_DURATION);
            redTranslation.addListener(collapseOnEnd);
            mGestureLineSet
                    .play(redTranslation)
                    .with(homeScale)
                    .with(
                            OpaUtils.getTranslationObjectAnimatorX(
                                    mBlue,
                                    OpaUtils.INTERPOLATOR_40_40,
                                    -transBg,
                                    mBlue.getX() - diamondTranslation,
                                    GESTURE_TRANSLATION_DURATION))
                    .with(
                            OpaUtils.getTranslationObjectAnimatorX(
                                    mYellow,
                                    OpaUtils.INTERPOLATOR_40_40,
                                    transRy,
                                    mYellow.getX(),
                                    GESTURE_TRANSLATION_DURATION))
                    .with(
                            OpaUtils.getTranslationObjectAnimatorX(
                                    mGreen,
                                    OpaUtils.INTERPOLATOR_40_40,
                                    transBg,
                                    mGreen.getX() + diamondTranslation,
                                    GESTURE_TRANSLATION_DURATION));
        }
        return mGestureLineSet;
    }

    private void cancelCurrentAnimation(String reason) {
        if (Trace.isEnabled()) {
            Trace.instant(
                    Trace.TRACE_TAG_APP, "OpaLayout.cancelCurrentAnimation: reason=" + reason);
        }
        if (!mCurrentAnimators.isEmpty()) {
            for (int i = mCurrentAnimators.size() - 1; i >= 0; i--) {
                Animator animator = mCurrentAnimators.valueAt(i);
                animator.removeAllListeners();
                animator.cancel();
            }
            mCurrentAnimators.clear();
            mAnimationState = ANIMATION_STATE_NONE;
        }
        if (mGestureAnimatorSet != null) {
            mGestureAnimatorSet.cancel();
            mGestureState = GESTURE_STATE_NONE;
        }
    }

    private void endCurrentAnimation(String reason) {
        // Stock begins this trace section and never ends it.
        if (Trace.isEnabled()) {
            Trace.traceBegin(
                    Trace.TRACE_TAG_APP, "OpaLayout.endCurrentAnimation: reason=" + reason);
        }
        if (!mCurrentAnimators.isEmpty()) {
            for (int i = mCurrentAnimators.size() - 1; i >= 0; i--) {
                Animator animator = mCurrentAnimators.valueAt(i);
                animator.removeAllListeners();
                animator.end();
            }
            mCurrentAnimators.clear();
        }
        mAnimationState = ANIMATION_STATE_NONE;
    }

    private void skipToStartingValue() {
        int size = mAnimatedViews.size();
        for (int i = 0; i < size; i++) {
            View v = mAnimatedViews.get(i);
            v.setScaleY(1);
            v.setScaleX(1);
            v.setTranslationY(0);
            v.setTranslationX(0);
            v.setAlpha(0);
        }
        mHalo.setAlpha(1f);
        mWhite.setAlpha(1f);
        mWhiteCutout.setAlpha(1f);
        mAnimationState = ANIMATION_STATE_NONE;
        mGestureState = GESTURE_STATE_NONE;
    }

    private void setDotsVisible() {
        int size = mAnimatedViews.size();
        for (int i = 0; i < size; i++) {
            mAnimatedViews.get(i).setAlpha(1);
        }
    }

    private float getDiamondTranslation() {
        return mResources.getDimensionPixelOffset(R.dimen.opa_diamond_translation);
    }

    private Animator getDiamondDotScaleAnimator(View v, Property<View, Float> property) {
        return getPropertyAnimator(
                v,
                property,
                DIAMOND_DOTS_SCALE_FACTOR,
                DIAMOND_ANIMATION_DURATION,
                Interpolators.FAST_OUT_SLOW_IN);
    }

    private Animator getDiamondHomeScaleAnimator(View v, Property<View, Float> property) {
        return getPropertyAnimator(
                v,
                property,
                DIAMOND_HOME_SCALE_FACTOR,
                DIAMOND_ANIMATION_DURATION,
                Interpolators.FAST_OUT_SLOW_IN);
    }

    private Animator getRetractAnimator(View v, Property<View, Float> property, float value) {
        return getPropertyAnimator(
                v, property, value, RETRACT_ANIMATION_DURATION, OpaUtils.INTERPOLATOR_40_OUT);
    }

    private void addRetractDotAnimators(ArraySet<Animator> animators, View v) {
        animators.add(getRetractAnimator(v, View.TRANSLATION_X, 0));
        animators.add(getRetractAnimator(v, View.TRANSLATION_Y, 0));
        animators.add(getRetractAnimator(v, View.SCALE_X, 1));
        animators.add(getRetractAnimator(v, View.SCALE_Y, 1));
    }

    private Animator getLineAnimator(
            View v, Property<View, Float> property, float value, boolean mainAxis) {
        return getPropertyAnimator(
                v,
                property,
                value,
                mainAxis ? LINE_ANIMATION_DURATION_Y : LINE_ANIMATION_DURATION_X,
                Interpolators.FAST_OUT_SLOW_IN);
    }

    private Animator getHomeDisappearAnimator(View v, Property<View, Float> property) {
        return getPropertyAnimator(
                v, property, 0, HOME_RESIZE_DURATION, HOME_DISAPPEAR_INTERPOLATOR);
    }

    private void addCollapseDotAnimators(ArraySet<Animator> animators, View v, int duration) {
        animators.add(
                getPropertyAnimator(
                        v,
                        mIsVertical ? View.TRANSLATION_Y : View.TRANSLATION_X,
                        0,
                        duration,
                        OpaUtils.INTERPOLATOR_40_OUT));
        animators.add(
                getPropertyAnimator(
                        v, View.SCALE_X, 1, DOTS_RESIZE_DURATION, OpaUtils.INTERPOLATOR_40_OUT));
        animators.add(
                getPropertyAnimator(
                        v, View.SCALE_Y, 1, DOTS_RESIZE_DURATION, OpaUtils.INTERPOLATOR_40_OUT));
    }

    private Animator getHomeReappearAnimator(View v, Property<View, Float> property) {
        return getPropertyAnimator(
                v, property, 1, HOME_REAPPEAR_DURATION, Interpolators.FAST_OUT_SLOW_IN);
    }

    private ObjectAnimator getGestureDotScaleAnimator(View v) {
        return OpaUtils.getScaleObjectAnimator(
                v, DIAMOND_DOTS_SCALE_FACTOR, DOTS_RESIZE_DURATION, Interpolators.FAST_OUT_SLOW_IN);
    }

    private ObjectAnimator getGestureDotAlphaAnimator(View v, int startDelay) {
        return OpaUtils.getAlphaObjectAnimator(
                v, 1, GESTURE_DOTS_ALPHA_DURATION, startDelay, Interpolators.LINEAR);
    }

    private static Animator getPropertyAnimator(
            View v,
            Property<View, Float> property,
            float endValue,
            int duration,
            Interpolator interpolator) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(v, property, endValue);
        animator.setDuration(duration);
        animator.setInterpolator(interpolator);
        return animator;
    }

    private static Animator getLongestAnim(ArraySet<Animator> animators) {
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
}
