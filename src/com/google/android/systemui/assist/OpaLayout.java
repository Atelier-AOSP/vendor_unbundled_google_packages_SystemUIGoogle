/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.Drawable;
import android.os.Trace;
import android.util.ArraySet;
import android.util.AttributeSet;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import com.android.internal.app.AssistUtils;
import com.android.systemui.Dependency;
import com.android.systemui.LauncherProxyService;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.navigationbar.views.buttons.ButtonInterface;
import com.android.systemui.navigationbar.views.buttons.KeyButtonDrawable;
import com.android.systemui.navigationbar.views.buttons.KeyButtonView;
import com.android.systemui.shared.system.QuickStepContract;

import com.google.android.systemui.res.R;

import java.util.ArrayList;

/** The navigation bar home button, with the Opa halo while Assistant handles long press home. */
public class OpaLayout extends FrameLayout implements ButtonInterface {
    private static final String TAG = "OpaLayout";

    // No animation is left to change the state, so it is always none.
    private static final int ANIMATION_STATE_NONE = 0;

    private final ArraySet<Animator> mCurrentAnimators = new ArraySet<>();
    private final ArrayList<View> mAnimatedViews = new ArrayList<>();

    private final LauncherProxyService.LauncherProxyListener mLauncherProxyListener =
            new LauncherProxyService.LauncherProxyListener() {
                @Override
                public void onConnectionChanged(boolean isConnected) {
                    updateOpaLayout();
                }
            };

    private LauncherProxyService mLauncherProxyService;
    private KeyButtonView mHome;
    private ImageView mWhite;
    private ImageView mWhiteCutout;
    private ImageView mHalo;
    private int mHomeDiameter;
    private boolean mOpaEnabled;
    private boolean mOpaEnabledNeedsUpdate;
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
        mHomeDiameter = getResources().getDimensionPixelSize(R.dimen.opa_disabled_home_diameter);

        Paint cutoutPaint = new Paint();
        cutoutPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        mWhiteCutout.setLayerType(LAYER_TYPE_HARDWARE, cutoutPaint);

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
                        AssistUtils.INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS)) {
            return false;
        }

        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // Stock also calls mCurrentAnimators.isEmpty() here and ignores the result, a
                // leftover of the removed dot animation.
                mTouchDownX = (int) ev.getRawX();
                mTouchDownY = (int) ev.getRawY();
                break;
            case MotionEvent.ACTION_MOVE:
                float slop = QuickStepContract.getQuickStepTouchSlopPx(getContext());
                if (Math.abs(ev.getRawX() - mTouchDownX) > slop
                        || Math.abs(ev.getRawY() - mTouchDownY) > slop) {
                    abortCurrentGesture();
                    return false;
                }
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
                    "OpaLayout.abortCurrentGesture: animState=" + ANIMATION_STATE_NONE);
        }
        mHome.abortCurrentGesture();
        cancelLongPress();
    }

    @Override
    public void setVertical(boolean vertical) {
        mHome.setVertical(vertical);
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

    /** Shows or hides the Opa halo; called through {@link OpaEnabledDispatcher}. */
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
        }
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
    }
}
