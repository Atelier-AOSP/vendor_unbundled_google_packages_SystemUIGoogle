/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors.config;

import android.content.Context;
import android.os.PowerManager;
import android.util.TypedValue;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;

import com.google.android.systemui.res.R;

import java.util.function.Consumer;

/** Adjusts the gesture sensitivity while the screen is off. */
public final class ScreenStateAdjustment {
    private final PowerManager mPowerManager;
    private final float mScreenOffAdjustment;
    private Consumer<ScreenStateAdjustment> mCallback;

    private final KeyguardUpdateMonitorCallback mKeyguardUpdateMonitorCallback =
            new KeyguardUpdateMonitorCallback() {
                @Override
                public void onFinishedGoingToSleep(int why) {
                    onSensitivityChanged();
                }

                @Override
                public void onStartedWakingUp() {
                    onSensitivityChanged();
                }
            };

    public ScreenStateAdjustment(
            Context context,
            PowerManager powerManager,
            KeyguardUpdateMonitor keyguardUpdateMonitor) {
        mPowerManager = powerManager;
        TypedValue typedValue = new TypedValue();
        context.getResources().getValue(R.dimen.elmyra_screen_off_adjustment, typedValue, true);
        mScreenOffAdjustment = typedValue.getFloat();
        keyguardUpdateMonitor.registerCallback(mKeyguardUpdateMonitorCallback);
    }

    /** Returns {@code sensitivity} adjusted for the current screen state. */
    public float adjustSensitivity(float sensitivity) {
        return !mPowerManager.isInteractive() ? sensitivity + mScreenOffAdjustment : sensitivity;
    }

    void setCallback(Consumer<ScreenStateAdjustment> callback) {
        mCallback = callback;
    }

    private void onSensitivityChanged() {
        if (mCallback != null) {
            mCallback.accept(this);
        }
    }
}
