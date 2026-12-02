/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.Region;
import android.metrics.LogMaker;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;

import com.android.internal.logging.MetricsLogger;
import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.systemui.DejankUtils;
import com.android.systemui.assist.AssistLogger;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.plugins.statusbar.StatusBarStateController;
import com.android.systemui.topwindoweffects.data.repository.InvocationEffectGestureController;

import com.google.android.systemui.res.R;

import dagger.Lazy;

import java.util.Locale;

import javax.inject.Inject;

/** Assistant invocation UI used when the next-generation assistant is the current assistant. */
@SysUISingleton
public class NgaUiController
        implements AssistManager.UiController,
                ViewTreeObserver.OnComputeInternalInsetsListener,
                StatusBarStateController.StateListener {
    private static final String TAG = "NgaUiController";

    private static final boolean VERBOSE =
            Build.TYPE.toLowerCase(Locale.ROOT).contains("debug")
                    || Build.TYPE.toLowerCase(Locale.ROOT).equals("eng");

    private static final PathInterpolator mProgressInterpolator =
            new PathInterpolator(.83f, 0, .84f, 1);

    private static final float GESTURE_PROGRESS_SCALE = 0.8f;
    private static final float SQUEEZE_PROGRESS_SCALE = 0.95f;
    private static final float PROMPT_MAX_ENABLE_PROGRESS = 0.9f;
    private static final long PROMPT_ENABLE_DELAY_MS = 200;
    private static final long WAKE_LOCK_TIMEOUT_MS = 2000;
    private static final float SAMPLING_AREA_BOTTOM_OFFSET_SP = 20;
    private static final float SAMPLING_AREA_HEIGHT_DP = 160;

    private final Context mContext;
    private final Handler mUiHandler = new Handler(Looper.getMainLooper());
    private final AssistLogger mAssistLogger;
    private final OverlayUiHost mUiHost;
    private final ScrimController mScrimController;
    private final LightnessProvider mLightnessProvider;
    private final Lazy<AssistManager> mAssistManager;
    private final NavBarFadeController mNavBarFadeController;
    private final InvocationEffectGestureController mInvocationEffectGestureController;
    private final PowerManager.WakeLock mWakeLock;
    private final AssistantInvocationLightsView mInvocationLightsView;
    private final PromptView mPromptView;

    private boolean mHasDarkBackground = false;
    private boolean mIsMonitoringColor = false;
    private boolean mInvocationInProgress = false;
    private boolean mShowingAssistUi = false;
    private boolean mShouldKeepWakeLock = false;
    private long mLastInvocationStartTime = 0;
    private long mColorMonitoringStart = 0;

    // Stock still injects TimeoutManager, AssistantPresenceHandler and FlingVelocityWrapper, but
    // R8 removed everything they did, so none is used here.
    @Inject
    NgaUiController(
            Context context,
            TimeoutManager timeoutManager,
            AssistantPresenceHandler assistantPresenceHandler,
            TouchInsideHandler touchInsideHandler,
            OverlayUiHost uiHost,
            ScrimController scrimController,
            LightnessProvider lightnessProvider,
            StatusBarStateController statusBarStateController,
            Lazy<AssistManager> assistManager,
            FlingVelocityWrapper flingVelocity,
            NavBarFadeController navBarFadeController,
            AssistLogger assistLogger,
            InvocationEffectGestureController invocationEffectGestureController) {
        mContext = context;
        mAssistLogger = assistLogger;
        mUiHost = uiHost;
        mScrimController = scrimController;
        mLightnessProvider = lightnessProvider;
        mAssistManager = assistManager;
        mNavBarFadeController = navBarFadeController;
        mInvocationEffectGestureController = invocationEffectGestureController;

        lightnessProvider.setListener(this::onLightnessUpdate);
        touchInsideHandler.setFallback(this::closeNgaUi);
        mWakeLock =
                context.getSystemService(PowerManager.class)
                        .newWakeLock(
                                PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                                        | PowerManager.ACQUIRE_CAUSES_WAKEUP
                                        | PowerManager.ON_AFTER_RELEASE,
                                "Assist (NGA)");
        scrimController.setVisibilityListener(visibility -> refresh());

        mInvocationLightsView = mUiHost.getParent().findViewById(R.id.invocation_lights);
        mInvocationLightsView.setGoogleAssistant(true);
        mPromptView = mUiHost.getParent().findViewById(R.id.prompt);
        mPromptView.setHasDarkBackground(mHasDarkBackground);

        statusBarStateController.addCallback(this);
        refresh();
    }

    @Override
    public void onInvocationProgress(int type, float progress) {
        if (type == AssistManager.INVOCATION_TYPE_GESTURE
                && mInvocationEffectGestureController.isGestureEffectEnabled()) {
            mInvocationEffectGestureController.onGestureProgress(progress);
            return;
        }

        boolean invocationWasInProgress = mInvocationInProgress;
        if (progress < 1) {
            mInvocationInProgress = progress > 0;
            if (!invocationWasInProgress && mInvocationInProgress) {
                mLastInvocationStartTime = SystemClock.uptimeMillis();
            }
            if (!mInvocationInProgress) {
                mPromptView.disable();
            } else if (progress < PROMPT_MAX_ENABLE_PROGRESS
                    && SystemClock.uptimeMillis() - mLastInvocationStartTime
                            > PROMPT_ENABLE_DELAY_MS) {
                mPromptView.enable();
            }
            setProgress(
                    type,
                    type == AssistManager.INVOCATION_TYPE_OTHER
                            ? SQUEEZE_PROGRESS_SCALE * progress
                            : mProgressInterpolator.getInterpolation(
                                    GESTURE_PROGRESS_SCALE * progress));
        }
        logInvocationProgressMetrics(type, progress, invocationWasInProgress);
    }

    @Override
    public void onGestureCompletion(float velocity) {
        if (mInvocationEffectGestureController.isGestureEffectEnabled()) {
            mInvocationEffectGestureController.onGestureCompletion();
            return;
        }

        completeInvocation(AssistManager.INVOCATION_TYPE_GESTURE);
        logInvocationProgressMetrics(
                AssistManager.INVOCATION_TYPE_GESTURE, 1, mInvocationInProgress);
    }

    @Override
    public void hide() {
        if (mInvocationEffectGestureController.isGestureEffectEnabled()) {
            mInvocationEffectGestureController.hideGestureEffect();
            return;
        }

        mInvocationInProgress = false;
        mPromptView.disable();
        refresh();
    }

    @Override
    public void onDozingChanged(boolean isDozing) {
        if (Looper.myLooper() != mUiHandler.getLooper()) {
            mUiHandler.post(() -> onDozingChanged(isDozing));
            return;
        }

        mScrimController.setIsDozing(isDozing);
        if (isDozing && mShowingAssistUi) {
            DejankUtils.whitelistIpcs(this::closeNgaUi);
        }
    }

    @Override
    public void onComputeInternalInsets(ViewTreeObserver.InternalInsetsInfo inoutInfo) {
        inoutInfo.setTouchableInsets(ViewTreeObserver.InternalInsetsInfo.TOUCHABLE_INSETS_REGION);
        Region touchableRegion = new Region();
        Region visibleRegion = new Region();
        mScrimController
                .getTouchableRegion()
                .ifPresent(region -> visibleRegion.op(region, Region.Op.UNION));
        touchableRegion.op(visibleRegion, Region.Op.UNION);
        inoutInfo.touchableRegion.set(touchableRegion);
    }

    void refresh() {
        boolean showingAssistUi = mScrimController.isVisible() || mInvocationInProgress;
        setColorMonitoringState(showingAssistUi);
        if (mShowingAssistUi != showingAssistUi) {
            mShowingAssistUi = showingAssistUi;
            mUiHost.setAssistState(showingAssistUi);
            if (showingAssistUi) {
                mUiHost.getParent().getViewTreeObserver().addOnComputeInternalInsetsListener(this);
            } else {
                mUiHost.getParent()
                        .getViewTreeObserver()
                        .removeOnComputeInternalInsetsListener(this);
            }
        }
        if (mShouldKeepWakeLock != showingAssistUi) {
            mShouldKeepWakeLock = showingAssistUi;
            if (showingAssistUi) {
                mWakeLock.acquire(WAKE_LOCK_TIMEOUT_MS);
            } else {
                mWakeLock.release();
            }
        }
        mNavBarFadeController.onSystemVisibilityChanged(!mInvocationInProgress);
    }

    private void setColorMonitoringState(boolean enable) {
        if (mIsMonitoringColor == enable) {
            return;
        }
        if (enable
                && mScrimController.isVisible()
                && mScrimController.getSurfaceControllerHandle() == null) {
            return;
        }

        mIsMonitoringColor = enable;
        if (enable) {
            int bottom =
                    getDisplaySize().y
                            - (int)
                                    mContext.getResources()
                                            .getDimension(R.dimen.transcription_space_bottom_margin)
                            - (int)
                                    TypedValue.applyDimension(
                                            TypedValue.COMPLEX_UNIT_SP,
                                            SAMPLING_AREA_BOTTOM_OFFSET_SP,
                                            mContext.getResources().getDisplayMetrics());
            int top = bottom - convertDpToPx(SAMPLING_AREA_HEIGHT_DP);
            Rect samplingArea = new Rect(0, top, getDisplaySize().x, bottom);
            mColorMonitoringStart = SystemClock.elapsedRealtime();
            mLightnessProvider.enableColorMonitoring(
                    true, samplingArea, mScrimController.getSurfaceControllerHandle());
        } else {
            mLightnessProvider.enableColorMonitoring(false, null, null);
            mScrimController.onLightnessInvalidated();
        }
    }

    private void onLightnessUpdate(float medianLightness) {
        if (mColorMonitoringStart > 0) {
            long elapsed = SystemClock.elapsedRealtime() - mColorMonitoringStart;
            if (VERBOSE) {
                Log.d(
                        TAG,
                        "Got lightness update (" + medianLightness + ") after " + elapsed + " ms");
            }
            mColorMonitoringStart = 0;
        }
        mScrimController.onLightnessUpdate(medianLightness);
        boolean hasDarkBackground = medianLightness <= ScrimController.DARK_LIGHTNESS_THRESHOLD;
        if (mHasDarkBackground != hasDarkBackground) {
            mHasDarkBackground = hasDarkBackground;
            mPromptView.setHasDarkBackground(hasDarkBackground);
        }
        refresh();
    }

    private void completeInvocation(int type) {
        setProgress(type, 0);
        mInvocationInProgress = false;
        mInvocationLightsView.hide();
        mScrimController.setInvocationProgress(0);
        refresh();
    }

    private void setProgress(int type, float progress) {
        mInvocationLightsView.onInvocationProgress(progress);
        mScrimController.setInvocationProgress(progress);
        mPromptView.onInvocationProgress(type, progress);
        refresh();
    }

    private void closeNgaUi() {
        mAssistManager.get().hideAssist();
        hide();
    }

    private void logInvocationProgressMetrics(
            int type, float progress, boolean invocationWasInProgress) {
        if (invocationWasInProgress || progress <= 0) {
            return;
        }

        mAssistLogger.reportAssistantInvocationEventFromLegacy(
                type,
                /* isInvocationComplete= */ false,
                /* assistantComponent= */ null,
                /* legacyDeviceState= */ null);
        MetricsLogger.action(
                new LogMaker(MetricsEvent.ASSISTANT)
                        .setType(MetricsEvent.TYPE_ACTION)
                        .setSubtype(mAssistManager.get().toLoggingSubType(type)));
    }

    private Point getDisplaySize() {
        Point size = new Point();
        getDefaultDisplay().getRealSize(size);
        return size;
    }

    private int convertDpToPx(float dp) {
        DisplayMetrics metrics = new DisplayMetrics();
        getDefaultDisplay().getRealMetrics(metrics);
        return (int) Math.ceil(dp * metrics.density);
    }

    private Display getDefaultDisplay() {
        return mContext.getSystemService(WindowManager.class).getDefaultDisplay();
    }
}
