/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.os.PowerManager;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.dagger.qualifiers.Main;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture while the device is not interactive. */
public class PowerState extends Gate {
    private final PowerManager mPowerManager;
    private final KeyguardUpdateMonitor mKeyguardUpdateMonitor;
    private final KeyguardUpdateMonitorCallback mKeyguardUpdateMonitorCallback =
            new KeyguardUpdateMonitorCallback() {
                @Override
                public void onFinishedGoingToSleep(int why) {
                    notifyListener();
                }

                @Override
                public void onStartedWakingUp() {
                    notifyListener();
                }
            };

    @Inject
    public PowerState(
            @Main Executor executor,
            PowerManager powerManager,
            KeyguardUpdateMonitor keyguardUpdateMonitor) {
        super(executor);
        mPowerManager = powerManager;
        mKeyguardUpdateMonitor = keyguardUpdateMonitor;
    }

    @Override
    protected boolean isBlocked() {
        return !mPowerManager.isInteractive();
    }

    @Override
    protected void onActivate() {
        mKeyguardUpdateMonitor.registerCallback(mKeyguardUpdateMonitorCallback);
    }

    @Override
    protected void onDeactivate() {
        mKeyguardUpdateMonitor.removeCallback(mKeyguardUpdateMonitorCallback);
    }
}
