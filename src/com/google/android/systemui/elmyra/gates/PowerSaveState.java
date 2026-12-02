/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;

import com.android.systemui.broadcast.BroadcastDispatcher;
import com.android.systemui.dagger.qualifiers.Main;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture while battery saver is on and the screen is off. */
public final class PowerSaveState extends Gate {
    private final PowerManager mPowerManager;
    private final BroadcastDispatcher mBroadcastDispatcher;
    private final Object mLock = new Object();
    private boolean mBatterySaverEnabled;
    private boolean mIsDeviceInteractive;
    private final BroadcastReceiver mReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    refreshStatus();
                    notifyListener();
                }
            };

    @Inject
    public PowerSaveState(
            @Main Executor executor,
            PowerManager powerManager,
            BroadcastDispatcher broadcastDispatcher) {
        super(executor);
        mPowerManager = powerManager;
        mBroadcastDispatcher = broadcastDispatcher;
    }

    @Override
    protected boolean isBlocked() {
        synchronized (mLock) {
            return mBatterySaverEnabled && !mIsDeviceInteractive;
        }
    }

    @Override
    protected void onActivate() {
        IntentFilter filter = new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        mBroadcastDispatcher.registerReceiver(mReceiver, filter);
        refreshStatus();
    }

    @Override
    protected void onDeactivate() {
        mBroadcastDispatcher.unregisterReceiver(mReceiver);
    }

    private void refreshStatus() {
        synchronized (mLock) {
            mBatterySaverEnabled =
                    mPowerManager.getPowerSaveState(PowerManager.ServiceType.OPTIONAL_SENSORS)
                            .batterySaverEnabled;
            mIsDeviceInteractive = mPowerManager.isInteractive();
        }
    }
}
