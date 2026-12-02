/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import com.android.internal.app.AssistUtils;
import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.assist.AssistManagerGoogle;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import javax.inject.Inject;

/** Shows the assistant invocation: the home button in three-button mode, else the assist UI. */
@SysUISingleton
public final class AssistInvocationEffect implements FeedbackEffect {
    private final AssistManagerGoogle mAssistManager;
    private final OpaHomeButton mOpaHomeButton;
    // Kept as stock wires it; nothing calls it.
    private final OpaLockscreen mOpaLockscreen;

    @Inject
    public AssistInvocationEffect(
            AssistManagerGoogle assistManager,
            OpaHomeButton opaHomeButton,
            OpaLockscreen opaLockscreen) {
        mAssistManager = assistManager;
        mOpaHomeButton = opaHomeButton;
        mOpaLockscreen = opaLockscreen;
    }

    @Override
    public void onProgress(float progress, int stage) {
        if (mAssistManager.shouldUseHomeButtonAnimations()) {
            mOpaHomeButton.onProgress(progress, stage);
        } else {
            mAssistManager.onInvocationProgress(
                    AssistUtils.INVOCATION_TYPE_PHYSICAL_GESTURE, progress);
        }
    }

    @Override
    public void onRelease() {
        if (mAssistManager.shouldUseHomeButtonAnimations()) {
            mOpaHomeButton.onRelease();
        } else {
            mAssistManager.onInvocationProgress(AssistUtils.INVOCATION_TYPE_PHYSICAL_GESTURE, 0);
        }
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        if (mAssistManager.shouldUseHomeButtonAnimations()) {
            mOpaHomeButton.onResolve(detectionProperties);
        } else {
            mAssistManager.onInvocationProgress(AssistUtils.INVOCATION_TYPE_PHYSICAL_GESTURE, 1);
        }
    }
}
