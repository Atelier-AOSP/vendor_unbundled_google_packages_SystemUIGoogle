/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.telephony.TelephonyListenerManager;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture during a call. */
public final class TelephonyActivity extends Gate {
    private final TelephonyManager mTelephonyManager;
    private final TelephonyListenerManager mTelephonyListenerManager;
    private boolean mIsCallBlocked;
    private final TelephonyCallback.CallStateListener mPhoneStateListener =
            state -> {
                boolean isCallBlocked = state == TelephonyManager.CALL_STATE_OFFHOOK;
                if (isCallBlocked != mIsCallBlocked) {
                    mIsCallBlocked = isCallBlocked;
                    notifyListener();
                }
            };

    @Inject
    public TelephonyActivity(
            @Main Executor executor,
            TelephonyManager telephonyManager,
            TelephonyListenerManager telephonyListenerManager) {
        super(executor);
        mTelephonyManager = telephonyManager;
        mTelephonyListenerManager = telephonyListenerManager;
    }

    @Override
    protected boolean isBlocked() {
        return mIsCallBlocked;
    }

    @Override
    protected void onActivate() {
        mIsCallBlocked = mTelephonyManager.getCallState() == TelephonyManager.CALL_STATE_OFFHOOK;
        mTelephonyListenerManager.addCallStateListener(mPhoneStateListener);
    }

    @Override
    protected void onDeactivate() {
        mTelephonyListenerManager.removeCallStateListener(mPhoneStateListener);
    }
}
