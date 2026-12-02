/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.statusbar.notification.headsup.HeadsUpManager;
import com.android.systemui.statusbar.notification.headsup.OnHeadsUpChangedListener;

import com.google.android.systemui.elmyra.UserContentObserver;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.Optional;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Unpins heads-up notifications. */
public final class UnpinNotifications extends Action {
    private static final String TAG = "Elmyra/UnpinNotifications";

    private final Context mContext;
    private final Optional<HeadsUpManager> mHeadsUpManagerOptional;
    private boolean mHasPinnedHeadsUp;
    private boolean mSilenceSettingEnabled;

    private final OnHeadsUpChangedListener mHeadsUpChangedListener =
            new OnHeadsUpChangedListener() {
                @Override
                public void onHeadsUpPinnedModeChanged(boolean inPinnedMode) {
                    if (mHasPinnedHeadsUp != inPinnedMode) {
                        mHasPinnedHeadsUp = inPinnedMode;
                        notifyListener();
                    }
                }
            };

    @Inject
    public UnpinNotifications(
            Context context,
            @Main Executor executor,
            Optional<HeadsUpManager> headsUpManagerOptional) {
        super(executor, null);
        mContext = context;
        mHeadsUpManagerOptional = headsUpManagerOptional;
        if (mHeadsUpManagerOptional.isPresent()) {
            updateHeadsUpListener();
            new UserContentObserver(
                    context,
                    Settings.Secure.getUriFor(
                            Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED),
                    uri -> updateHeadsUpListener(),
                    true);
        } else {
            Log.w(TAG, "No HeadsUpManager");
        }
    }

    @Override
    public boolean isAvailable() {
        return mSilenceSettingEnabled && mHasPinnedHeadsUp;
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mHeadsUpManagerOptional.ifPresent(headsUpManager ->
                headsUpManager.unpinAll(true /* userUnPinned */, "UnpinNotifications"));
    }

    private void updateHeadsUpListener() {
        if (!mHeadsUpManagerOptional.isPresent()) {
            return;
        }
        boolean silenceSettingEnabled =
                Settings.Secure.getIntForUser(
                                mContext.getContentResolver(),
                                Settings.Secure.ASSIST_GESTURE_SILENCE_ALERTS_ENABLED,
                                1,
                                UserHandle.USER_CURRENT)
                        != 0;
        if (mSilenceSettingEnabled == silenceSettingEnabled) {
            return;
        }
        mSilenceSettingEnabled = silenceSettingEnabled;
        HeadsUpManager headsUpManager = mHeadsUpManagerOptional.get();
        if (mSilenceSettingEnabled) {
            mHasPinnedHeadsUp = headsUpManager.hasPinnedHeadsUp();
            headsUpManager.addListener(mHeadsUpChangedListener);
        } else {
            mHasPinnedHeadsUp = false;
            headsUpManager.removeListener(mHeadsUpChangedListener);
        }
        notifyListener();
    }
}
