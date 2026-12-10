/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.ambientmusic;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.SystemClock;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.Log;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.user.domain.interactor.SelectedUserInteractor;

import com.google.android.systemui.keyguard.domain.interactor.AmbientIndicationInteractor;
import com.google.android.systemui.keyguard.shared.AmbientIndicationMusicStatus;
import com.google.android.systemui.keyguard.shared.ExpandedIndicationData;
import com.google.android.systemui.keyguard.shared.ExtendedIndication;

public class AmbientIndicationService extends BroadcastReceiver {
    private static final String TAG = "AmbientIndication";

    private final AlarmManager mAlarmManager;
    private final AmbientIndicationInteractor mAmbientIndicationInteractor;
    private final KeyguardUpdateMonitorCallback mCallback =
            new KeyguardUpdateMonitorCallback() {
                @Override
                public void onUserSwitchComplete(int userId) {
                    onUserSwitched();
                }
            };
    private final Context mContext;
    private final AlarmManager.OnAlarmListener mHideIndicationListener;
    private final KeyguardUpdateMonitor mKeyguardUpdateMonitor;
    private final SelectedUserInteractor mSelectedUserInteractor;
    private boolean mStarted;

    public AmbientIndicationService(
            AlarmManager alarmManager,
            Context context,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            SelectedUserInteractor selectedUserInteractor,
            AmbientIndicationInteractor ambientIndicationInteractor) {
        mContext = context;
        mAmbientIndicationInteractor = ambientIndicationInteractor;
        mAlarmManager = alarmManager;
        mSelectedUserInteractor = selectedUserInteractor;
        mKeyguardUpdateMonitor = keyguardUpdateMonitor;
        mHideIndicationListener = ambientIndicationInteractor::hideAmbientMusic;
    }

    public void start() {
        if (mStarted) {
            return;
        }
        mStarted = true;
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(
                "com.google.android.ambientindication.action.AMBIENT_INDICATION_SHOW");
        intentFilter.addAction(
                "com.google.android.ambientindication.action.AMBIENT_INDICATION_EXPAND");
        intentFilter.addAction(
                "com.google.android.ambientindication.action.AMBIENT_INDICATION_HIDE");
        intentFilter.addAction(
                "com.google.android.ambientindication.action.UPDATE_QUICK_AFFORDANCE_STATE");
        mContext.registerReceiverAsUser(
                this,
                UserHandle.ALL,
                intentFilter,
                "com.google.android.ambientindication.permission.AMBIENT_INDICATION",
                null,
                Context.RECEIVER_EXPORTED);
        mKeyguardUpdateMonitor.registerCallback(mCallback);
    }

    public int getCurrentUser() {
        return mSelectedUserInteractor.getSelectedUserId();
    }

    public boolean isForCurrentUser() {
        return getSendingUserId() == getCurrentUser() || getSendingUserId() == UserHandle.USER_ALL;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!isForCurrentUser()) {
            Log.i(TAG, "Suppressing ambient, not for this user.");
            return;
        }

        int version = intent.getIntExtra("com.google.android.ambientindication.extra.VERSION", 0);
        if (version != 1) {
            Log.e(
                    TAG,
                    "AmbientIndicationApi.EXTRA_VERSION is 1, but received an intent with version "
                            + version
                            + ", dropping intent.");
            return;
        }

        CharSequence text =
                intent.getCharSequenceExtra("com.google.android.ambientindication.extra.TEXT");
        PendingIntent openIntent =
                intent.getParcelableExtra(
                        "com.google.android.ambientindication.extra.OPEN_INTENT",
                        PendingIntent.class);
        PendingIntent favoritingIntent =
                intent.getParcelableExtra(
                        "com.google.android.ambientindication.extra.FAVORITING_INTENT",
                        PendingIntent.class);
        CharSequence songTitle =
                intent.getCharSequenceExtra(
                        "com.google.android.ambientindication.extra.SONG_TITLE");
        CharSequence artistName =
                intent.getCharSequenceExtra(
                        "com.google.android.ambientindication.extra.ARTIST_NAME");
        long ttlMillis =
                Math.min(
                        Math.max(
                                intent.getLongExtra(
                                        "com.google.android.ambientindication.extra.TTL_MILLIS",
                                        180000L),
                                0L),
                        180000L);

        switch (intent.getAction()) {
            case "com.google.android.ambientindication.action.AMBIENT_INDICATION_HIDE":
                mAlarmManager.cancel(mHideIndicationListener);
                mAmbientIndicationInteractor.hideAmbientMusic();
                Log.i(TAG, "Hiding ambient indication.");
                break;
            case "com.google.android.ambientindication.action.AMBIENT_INDICATION_SHOW":
                {
                    boolean skipUnlock =
                            intent.getBooleanExtra(
                                    "com.google.android.ambientindication.extra.SKIP_UNLOCK",
                                    false);
                    int iconOverride =
                            intent.getIntExtra(
                                    "com.google.android.ambientindication.extra.ICON_OVERRIDE", 0);
                    String iconDescription =
                            intent.getStringExtra(
                                    "com.google.android.ambientindication.extra.ICON_DESCRIPTION");
                    boolean useExtendedInteraction =
                            intent.getBooleanExtra(
                                    "com.google.android.ambientindication.extra.USE_EXTENDED_INTERACTION",
                                    false);
                    Log.i(TAG, "Using extended interaction: " + useExtendedInteraction);

                    if (useExtendedInteraction) {
                        mAmbientIndicationInteractor.setAmbientMusic(
                                text,
                                openIntent,
                                favoritingIntent,
                                iconOverride,
                                skipUnlock,
                                iconDescription,
                                new ExtendedIndication(
                                        songTitle,
                                        artistName,
                                        intent.getParcelableExtra(
                                                "com.google.android.ambientindication.extra.EXPAND_INTENT",
                                                PendingIntent.class),
                                        intent.getBooleanExtra(
                                                "com.google.android.ambientindication.extra.IS_RECOGNITION_RESULT",
                                                false),
                                        intent.getBooleanExtra(
                                                "com.google.android.ambientindication.extra.IS_SONG_SEARCHING",
                                                false),
                                        null));
                    } else {
                        mAmbientIndicationInteractor.setAmbientMusic(
                                text,
                                openIntent,
                                favoritingIntent,
                                iconOverride,
                                skipUnlock,
                                iconDescription,
                                null);
                    }
                    mAlarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + ttlMillis,
                            "AmbientIndication",
                            mContext.getMainExecutor(),
                            mHideIndicationListener);
                    Log.i(TAG, "Showing ambient indication.");
                    break;
                }
            case "com.google.android.ambientindication.action.UPDATE_QUICK_AFFORDANCE_STATE":
                {
                    boolean isEnabled =
                            intent.getBooleanExtra(
                                    "com.google.android.ambientindication.extra.IS_ENABLED", false);
                    boolean isActive =
                            intent.getBooleanExtra(
                                    "com.google.android.ambientindication.extra.IS_ACTIVE", false);
                    Log.d(
                            TAG,
                            "Received ACTION_UPDATE_QUICK_AFFORDANCE_STATE: isEnabled="
                                    + isEnabled
                                    + ", isActive="
                                    + isActive);
                    mAmbientIndicationInteractor
                            .getAmbientIndicationRepository()
                            .getAmbientMusicStatus()
                            .setValue(new AmbientIndicationMusicStatus(isEnabled, isActive));
                    break;
                }
            case "com.google.android.ambientindication.action.AMBIENT_INDICATION_EXPAND":
                {
                    String albumArtUriString =
                            intent.getStringExtra(
                                    "com.google.android.ambientindication.extra.ALBUM_ART_URI");
                    Uri albumArtUri =
                            TextUtils.isEmpty(albumArtUriString)
                                    ? null
                                    : Uri.parse(albumArtUriString);
                    boolean isFavorite =
                            intent.getBooleanExtra(
                                    "com.google.android.ambientindication.extra.IS_FAVORITE",
                                    false);
                    PendingIntent dmpIntent =
                            intent.getParcelableExtra(
                                    "com.google.android.ambientindication.extra.DMP_INTENT",
                                    PendingIntent.class);
                    String dmpPackageName =
                            intent.getStringExtra(
                                    "com.google.android.ambientindication.extra.DMP_PACKAGE_NAME");

                    ExpandedIndicationData expandedIndicationData =
                            new ExpandedIndicationData(
                                    dmpIntent, dmpPackageName, albumArtUri, isFavorite);

                    mAmbientIndicationInteractor.setAmbientMusic(
                            text,
                            openIntent,
                            favoritingIntent,
                            0,
                            false,
                            "",
                            new ExtendedIndication(
                                    songTitle,
                                    artistName,
                                    null,
                                    true,
                                    false,
                                    expandedIndicationData));
                    mAlarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + ttlMillis,
                            "AmbientIndication",
                            mContext.getMainExecutor(),
                            mHideIndicationListener);
                    Log.i(TAG, "Showing expanded ambient indication.");
                    break;
                }
        }
    }

    public void onUserSwitched() {
        mAmbientIndicationInteractor.hideAmbientMusic();
    }
}
