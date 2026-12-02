/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.telephony.TelephonyListenerManager;

import com.google.android.systemui.elmyra.UserContentObserver;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Silences the ringer of an incoming call. */
public final class SilenceCall extends Action {
    private final Context mContext;
    private final TelecomManager mTelecomManager;
    private final TelephonyManager mTelephonyManager;
    private final TelephonyListenerManager mTelephonyListenerManager;
    private boolean mIsPhoneRinging;
    private boolean mSilenceSettingEnabled;

    private final TelephonyCallback.CallStateListener mPhoneStateListener =
            state -> {
                boolean isPhoneRinging = state == TelephonyManager.CALL_STATE_RINGING;
                if (mIsPhoneRinging != isPhoneRinging) {
                    mIsPhoneRinging = isPhoneRinging;
                    notifyListener();
                }
            };

    @Inject
    public SilenceCall(
            Context context,
            @Main Executor executor,
            TelephonyListenerManager telephonyListenerManager) {
        super(executor, null);
        mContext = context;
        mTelecomManager = context.getSystemService(TelecomManager.class);
        mTelephonyManager = context.getSystemService(TelephonyManager.class);
        mTelephonyListenerManager = telephonyListenerManager;
        updatePhoneStateListener();
        new UserContentObserver(
                context,
                Settings.Secure.getUriFor(Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED),
                uri -> updatePhoneStateListener(),
                true);
    }

    @Override
    public boolean isAvailable() {
        return mSilenceSettingEnabled && mIsPhoneRinging;
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mTelecomManager.silenceRinger();
    }

    private void updatePhoneStateListener() {
        boolean silenceSettingEnabled =
                Settings.Secure.getIntForUser(
                                mContext.getContentResolver(),
                                Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED,
                                1,
                                UserHandle.USER_CURRENT)
                        != 0;
        if (silenceSettingEnabled == mSilenceSettingEnabled) {
            return;
        }
        mSilenceSettingEnabled = silenceSettingEnabled;
        if (mSilenceSettingEnabled) {
            mTelephonyListenerManager.addCallStateListener(mPhoneStateListener);
        } else {
            mTelephonyListenerManager.removeCallStateListener(mPhoneStateListener);
        }
        mIsPhoneRinging = mTelephonyManager.getCallState() == TelephonyManager.CALL_STATE_RINGING;
        notifyListener();
    }

    @Override
    public String toString() {
        return super.toString() + " [mSilenceSettingEnabled -> " + mSilenceSettingEnabled + "]";
    }
}
