/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.os.PowerManager;
import android.os.SystemClock;

import com.android.systemui.statusbar.policy.KeyguardStateController;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

import javax.inject.Inject;

/** Pokes user activity when the gesture primes outside the keyguard. */
public final class UserActivity implements FeedbackEffect {
    private final KeyguardStateController mKeyguardStateController;
    private final PowerManager mPowerManager;
    private int mLastStage = GestureSensor.STAGE_NONE;
    private int mTriggerCount = 0;

    @Inject
    public UserActivity(
            KeyguardStateController keyguardStateController, PowerManager powerManager) {
        mKeyguardStateController = keyguardStateController;
        mPowerManager = powerManager;
    }

    @Override
    public void onProgress(float progress, int stage) {
        if (stage != mLastStage
                && stage == GestureSensor.STAGE_PRIMED
                && !mKeyguardStateController.isShowing()
                && mPowerManager != null) {
            mPowerManager.userActivity(
                    SystemClock.uptimeMillis(), PowerManager.USER_ACTIVITY_EVENT_OTHER, 0);
            mTriggerCount++;
        }
        mLastStage = stage;
    }

    @Override
    public void onRelease() {}

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        mTriggerCount--;
    }

    @Override
    public String toString() {
        return super.toString() + " [mTriggerCount -> " + mTriggerCount + "]";
    }
}
