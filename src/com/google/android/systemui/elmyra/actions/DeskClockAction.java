/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import com.google.android.systemui.elmyra.UserContentObserver;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.concurrent.Executor;

/** Dismisses a firing Clock alert. */
public abstract class DeskClockAction extends Action {
    private static final String TAG = "Elmyra/DeskClockAction";
    private static final String SEND_ALERT_BROADCASTS =
            "com.android.systemui.permission.SEND_ALERT_BROADCASTS";

    private final Context mContext;
    private boolean mAlertFiring;
    private boolean mReceiverRegistered;

    private final BroadcastReceiver mAlertReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent.getAction().equals(getAlertAction())) {
                        mAlertFiring = true;
                    } else if (intent.getAction().equals(getDoneAction())) {
                        mAlertFiring = false;
                    }
                    notifyListener();
                }
            };

    public DeskClockAction(Context context, Executor executor) {
        super(executor, null);
        mContext = context;
        updateBroadcastReceiver();
        new UserContentObserver(
                context,
                Settings.Secure.getUriFor(Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED),
                uri -> updateBroadcastReceiver(),
                true);
    }

    protected abstract Intent createDismissIntent();

    protected abstract String getAlertAction();

    protected abstract String getDoneAction();

    @Override
    public boolean isAvailable() {
        return mAlertFiring;
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        try {
            Intent intent = createDismissIntent();
            ActivityOptions options = ActivityOptions.makeBasic();
            options.setDisallowEnterPictureInPictureWhileLaunching(true);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra(
                    Intent.EXTRA_REFERRER, Uri.parse("android-app://" + mContext.getPackageName()));
            mContext.startActivityAsUser(intent, options.toBundle(), UserHandle.CURRENT);
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "Failed to dismiss alert", e);
        }
        mAlertFiring = false;
        notifyListener();
    }

    private void updateBroadcastReceiver() {
        mAlertFiring = false;
        if (mReceiverRegistered) {
            mContext.unregisterReceiver(mAlertReceiver);
            mReceiverRegistered = false;
        }
        boolean silenceAlertsEnabled =
                Settings.Secure.getIntForUser(
                                mContext.getContentResolver(),
                                Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED,
                                1,
                                UserHandle.USER_CURRENT)
                        != 0;
        if (silenceAlertsEnabled) {
            IntentFilter filter = new IntentFilter();
            filter.addAction(getAlertAction());
            filter.addAction(getDoneAction());
            mContext.registerReceiverAsUser(
                    mAlertReceiver,
                    UserHandle.CURRENT,
                    filter,
                    SEND_ALERT_BROADCASTS,
                    null /* scheduler */,
                    Context.RECEIVER_EXPORTED);
            mReceiverRegistered = true;
        }
        notifyListener();
    }

    @Override
    public String toString() {
        return super.toString() + " [mReceiverRegistered -> " + mReceiverRegistered + "]";
    }
}
