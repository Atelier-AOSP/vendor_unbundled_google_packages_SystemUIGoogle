/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.app.KeyguardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.internal.app.AssistUtils;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shade.ShadeController;
import com.android.systemui.tuner.TunerService;

import com.google.android.systemui.assist.AssistManagerGoogle;
import com.google.android.systemui.assist.OpaEnabledListener;
import com.google.android.systemui.elmyra.UserContentObserver;
import com.google.android.systemui.elmyra.feedback.AssistInvocationEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.Collections;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Launches the assistant. */
@SysUISingleton
public final class LaunchOpa extends Action implements TunerService.Tunable {
    private static final String ASSIST_GESTURE_ANY_ASSISTANT = "assist_gesture_any_assistant";
    private static final String TRIGGERED_BY = "triggered_by";
    // Opa invocation sources; AOSP has no constants for them.
    private static final int TRIGGERED_BY_ACTIVE_EDGE = 13;
    private static final int TRIGGERED_BY_ACTIVE_EDGE_LOCKED = 14;
    private static final String LATENCY_ID = "latency_id";

    private final Context mContext;
    private final ShadeController mShadeController;
    private final AssistManagerGoogle mAssistManager;
    private final KeyguardManager mKeyguardManager;
    private boolean mIsGestureEnabled;
    private boolean mIsOpaEnabled;
    private boolean mEnableForAnyAssistant;

    private final OpaEnabledListener mOpaEnabledListener =
            (context, isOpaEligible, isAgsaAssistant, isOpaEnabled, isLongPressHomeEnabled) -> {
                boolean opaEnabled =
                        isOpaEligible
                                && (isAgsaAssistant || mEnableForAnyAssistant)
                                && isOpaEnabled;
                if (mIsOpaEnabled != opaEnabled) {
                    mIsOpaEnabled = opaEnabled;
                    notifyListener();
                }
            };

    @Inject
    public LaunchOpa(
            Context context,
            @Main Executor executor,
            ShadeController shadeController,
            AssistManagerGoogle assistManager,
            KeyguardManager keyguardManager,
            TunerService tunerService,
            AssistInvocationEffect assistInvocationEffect) {
        super(executor, Collections.singletonList(assistInvocationEffect));
        mContext = context;
        mShadeController = shadeController;
        mAssistManager = assistManager;
        mKeyguardManager = keyguardManager;
        mIsGestureEnabled = isGestureEnabled();
        new UserContentObserver(
                context,
                Settings.Secure.getUriFor(Settings.Secure.ASSIST_GESTURE_ENABLED),
                uri -> updateGestureEnabled(),
                true);
        tunerService.addTunable(this, ASSIST_GESTURE_ANY_ASSISTANT);
        mEnableForAnyAssistant =
                Settings.Secure.getInt(
                                context.getContentResolver(), ASSIST_GESTURE_ANY_ASSISTANT, 0)
                        == 1;
        mAssistManager.addOpaEnabledListener(mOpaEnabledListener);
    }

    @Override
    public boolean isAvailable() {
        return mIsGestureEnabled && mIsOpaEnabled;
    }

    @Override
    public void onProgress(float progress, int stage) {
        updateFeedbackEffects(progress, stage);
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mShadeController.cancelExpansionAndCollapseShade();
        triggerFeedbackEffects(detectionProperties);
        launchOpa(detectionProperties != null ? detectionProperties.getActionId() : 0);
    }

    /** Starts the assistant for the gesture with latency id {@code actionId}. */
    public void launchOpa(long actionId) {
        Bundle args = new Bundle();
        args.putInt(
                TRIGGERED_BY,
                mKeyguardManager.isKeyguardLocked()
                        ? TRIGGERED_BY_ACTIVE_EDGE_LOCKED
                        : TRIGGERED_BY_ACTIVE_EDGE);
        args.putLong(LATENCY_ID, actionId);
        args.putInt(AssistUtils.INVOCATION_TYPE_KEY, AssistUtils.INVOCATION_TYPE_PHYSICAL_GESTURE);
        mAssistManager.startAssist(args);
    }

    @Override
    public void onTuningChanged(String key, String newValue) {
        if (ASSIST_GESTURE_ANY_ASSISTANT.equals(key)) {
            mEnableForAnyAssistant = "1".equals(newValue);
            mAssistManager.dispatchOpaEnabledState();
        }
    }

    private boolean isGestureEnabled() {
        return Settings.Secure.getIntForUser(
                        mContext.getContentResolver(),
                        Settings.Secure.ASSIST_GESTURE_ENABLED,
                        1,
                        UserHandle.USER_CURRENT)
                != 0;
    }

    private void updateGestureEnabled() {
        boolean gestureEnabled = isGestureEnabled();
        if (mIsGestureEnabled != gestureEnabled) {
            mIsGestureEnabled = gestureEnabled;
            notifyListener();
        }
    }

    @Override
    public String toString() {
        return super.toString()
                + " [mIsGestureEnabled -> "
                + mIsGestureEnabled
                + "; mIsOpaEnabled -> "
                + mIsOpaEnabled
                + "]";
    }
}
