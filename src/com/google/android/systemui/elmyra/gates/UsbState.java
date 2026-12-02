/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbManager;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.concurrency.DelayableExecutor;

import com.google.android.systemui.elmyra.ElmyraModule;

import javax.inject.Inject;
import javax.inject.Named;

/** Blocks the gesture briefly when USB connects or disconnects. */
@SysUISingleton
public final class UsbState extends TransientGate {
    private final Context mContext;
    private boolean mUsbConnected;
    private final BroadcastReceiver mUsbReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    boolean connected = intent.getBooleanExtra(UsbManager.USB_CONNECTED, false);
                    if (connected != mUsbConnected) {
                        mUsbConnected = connected;
                        block();
                    }
                }
            };

    @Inject
    public UsbState(
            @Application Context context,
            @Main DelayableExecutor executor,
            @Named(ElmyraModule.USB_GATE_DURATION) int gateDuration) {
        super(executor, gateDuration);
        mContext = context;
    }

    @Override
    protected void onActivate() {
        IntentFilter filter = new IntentFilter(UsbManager.ACTION_USB_STATE);
        Intent stickyIntent = mContext.registerReceiver(null, filter);
        if (stickyIntent != null) {
            mUsbConnected = stickyIntent.getBooleanExtra(UsbManager.USB_CONNECTED, false);
        }
        mContext.registerReceiver(mUsbReceiver, filter);
    }

    @Override
    protected void onDeactivate() {
        mContext.unregisterReceiver(mUsbReceiver);
    }
}
