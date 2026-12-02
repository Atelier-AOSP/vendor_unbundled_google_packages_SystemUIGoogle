/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.concurrency.DelayableExecutor;

import com.google.android.systemui.elmyra.ElmyraModule;

import javax.inject.Inject;
import javax.inject.Named;

/** Blocks the gesture briefly when a charger is plugged in or removed. */
@SysUISingleton
public final class ChargingState extends TransientGate {
    private final Context mContext;
    private final BroadcastReceiver mPowerReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    block();
                }
            };

    @Inject
    public ChargingState(
            @Application Context context,
            @Main DelayableExecutor executor,
            @Named(ElmyraModule.CHARGING_GATE_DURATION) int gateDuration) {
        super(executor, gateDuration);
        mContext = context;
    }

    @Override
    protected void onActivate() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        mContext.registerReceiver(mPowerReceiver, filter);
    }

    @Override
    protected void onDeactivate() {
        mContext.unregisterReceiver(mPowerReceiver);
    }
}
