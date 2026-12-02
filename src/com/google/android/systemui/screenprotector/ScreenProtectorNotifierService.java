/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenprotector;

import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.NOTIFICATION_ENABLED;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.NOTIFICATION_RESPONSE;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_NONE;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.IServiceCallback;
import android.os.Looper;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import com.google.android.systemui.res.R;
import com.google.input.algos.spd.IScreenProtectorDetectorListener;
import com.google.input.algos.spd.IScreenProtectorDetectorService;
import com.google.input.algos.spd.ScreenProtectorDetectorPacket;
import com.google.input.algos.spd.ScreenProtectorNotifierPacket;

/**
 * Listens to the touch HAL's screen protector detector and suggests turning the screen protector
 * mode (increased touch sensitivity) on or off.
 */
public final class ScreenProtectorNotifierService {
    private static final String TAG = "ScreenProtectorNotifierService";

    static final String INTERFACE_NAME = IScreenProtectorDetectorService.DESCRIPTOR + "/default";

    // ??? Not part of the AIDL: stock probably types the packet status as the byte-backed
    // algos.spd.ScreenProtectorStatus enum, whose enumerators no binary keeps.
    private static final byte STATUS_ABSENT = 0;
    private static final byte STATUS_PRESENT = 1;

    static final int NOTIFY_ID_PRESENT = 1;
    static final int NOTIFY_ID_ABSENT = 2;

    private static final String CHANNEL_ID = "ScreenProtectorNotificationChannel";

    // Settings.Secure keys owned by the Pixel touch settings.
    private static final String TOUCH_SENSITIVITY_ENABLED = "touch_sensitivity_enabled";
    private static final String ADAPTIVE_TOUCH_SENSITIVITY_ENABLED =
            "adaptive_touch_sensitivity_enabled";
    private static final String PROP_TOUCH_SENSITIVITY_MODE = "debug.touch_sensitivity_mode";

    // Broadcasts sent by the UDFPS screen protector and fingerprint enrollment flows.
    private static final String ACTION_UDFPS_SP_ATTACH =
            "com.google.android.biometric.screenprotector.preference.attach";
    private static final String ACTION_UDFPS_SP_DETACH =
            "com.google.android.biometric.screenprotector.preference.detach";
    private static final String ACTION_UDFPS_SP_START =
            "com.google.android.biometric.screenprotector.setup.start";
    private static final String ACTION_UDFPS_SP_STOP =
            "com.google.android.biometric.screenprotector.setup.stop";
    private static final String ACTION_UDFPS_ENROLL_START =
            "com.google.android.biometric.fingerprint.enroll.start";
    private static final String ACTION_UDFPS_ENROLL_STOP =
            "com.google.android.biometric.fingerprint.enroll.stop";
    private static final String PROP_UDFPS_SCREEN_PROTECTOR_CONFIG =
            "persist.fingerprint.screenprotector.config";
    // ??? Meaning unknown: the UDFPS screen protector config value that counts as no protector.
    private static final String UDFPS_SCREEN_PROTECTOR_CONFIG_NONE = "8022000";
    private static final long UDFPS_NOTIFICATION_TIMEOUT_MS = 15 * 60 * 1000;

    private final Context mContext;
    private final Object mServiceLock = new Object();
    private IScreenProtectorDetectorService mDetectorService;
    private NotificationManager mNotificationManager;
    private SharedPreferences.OnSharedPreferenceChangeListener mSharedPreferenceChangeListener;
    private ContentObserver mScreenProtectorModeObserver;
    private IntentFilter mUdfpsIntentFilter;
    private int mNotifyId = 0;
    private byte mStatus = -1;
    private long mUdfpsSpAttachTimestamp = 0;
    private long mUdfpsSpStartTimestamp = 0;
    private long mUdfpsSpEnrollStartTimestamp = 0;

    private final IServiceCallback.Stub mServiceCallback =
            new IServiceCallback.Stub() {
                @Override
                public void onRegistration(String name, IBinder binder) {
                    if (binder == null) {
                        Log.e(TAG, "ServiceCallback.onRegistration() binder is null.");
                        return;
                    }
                    if (!INTERFACE_NAME.equals(name)) {
                        Log.e(
                                TAG,
                                "onServiceRegistration name mismatch – received name: \""
                                        + name
                                        + "\", expected name: \""
                                        + INTERFACE_NAME
                                        + "\"");
                        return;
                    }
                    try {
                        binder.linkToDeath(() -> onServiceDied(binder), 0);
                        initialize();
                    } catch (RemoteException e) {
                        Log.e(
                                TAG,
                                "Failed to link to death on IScreenProtectorDetectorService.",
                                e);
                    }
                    Log.i(TAG, "IServiceCallback registered - " + INTERFACE_NAME);
                }
            };

    private final IScreenProtectorDetectorListener.Stub mListener =
            new IScreenProtectorDetectorListener.Stub() {
                @Override
                public void onScreenProtectorDetectorStatusUpdated(
                        ScreenProtectorDetectorPacket packet) {
                    onDetectorStatusUpdated(packet);
                }

                @Override
                public int getInterfaceVersion() {
                    return VERSION;
                }

                @Override
                public String getInterfaceHash() {
                    return HASH;
                }
            };

    private final BroadcastReceiver mUdfpsReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    onUdfpsBroadcast(intent.getAction());
                }
            };

    public ScreenProtectorNotifierService(Context context) {
        mContext = context;
        if (ServiceManager.isDeclared(INTERFACE_NAME)) {
            try {
                ServiceManager.registerForNotifications(INTERFACE_NAME, mServiceCallback);
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to register for notifications.", e);
            }
        } else {
            Log.i(TAG, INTERFACE_NAME + "not declared in manifest, will not send notification.");
        }
    }

    private void initialize() {
        mNotificationManager = mContext.getSystemService(NotificationManager.class);
        if (mNotificationManager == null) {
            Log.i(TAG, "Failed to initialize mNotificationManager.");
            return;
        }
        mSharedPreferenceChangeListener =
                new SharedPreferences.OnSharedPreferenceChangeListener() {
                    @Override
                    public void onSharedPreferenceChanged(
                            SharedPreferences sharedPreferences, String key) {
                        if (key.equals(NOTIFICATION_ENABLED)) {
                            updateNotificationPreference();
                        } else if (key.equals(NOTIFICATION_RESPONSE)) {
                            updateNotificationResponse();
                        }
                    }
                };
        ScreenProtectorSharedPreferenceUtils.getSharedPreferences(mContext)
                .registerOnSharedPreferenceChangeListener(mSharedPreferenceChangeListener);
        mScreenProtectorModeObserver =
                new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override
                    public void onChange(boolean selfChange) {
                        super.onChange(selfChange);
                        updateScreenProtectorMode();
                    }
                };
        mContext.getContentResolver()
                .registerContentObserver(
                        Settings.Secure.getUriFor(TOUCH_SENSITIVITY_ENABLED),
                        false,
                        mScreenProtectorModeObserver);
        if (isUdfpsScreenProtectorEnabled()) {
            mUdfpsIntentFilter = new IntentFilter();
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_SP_ATTACH);
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_SP_DETACH);
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_SP_START);
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_SP_STOP);
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_ENROLL_START);
            mUdfpsIntentFilter.addAction(ACTION_UDFPS_ENROLL_STOP);
            mContext.registerReceiver(
                    mUdfpsReceiver,
                    mUdfpsIntentFilter,
                    android.Manifest.permission.USE_BIOMETRIC_INTERNAL,
                    null,
                    Context.RECEIVER_EXPORTED);
        }
        synchronized (mServiceLock) {
            getScreenProtectorDetectorService();
            registerScreenProtectorDetectorLister();
        }
        updateNotificationPreference();
        updateScreenProtectorMode();
    }

    private void onServiceDied(IBinder binder) {
        synchronized (mServiceLock) {
            if (mDetectorService != null && mDetectorService.asBinder() == binder) {
                mDetectorService = null;
            }
        }
        if (isUdfpsScreenProtectorEnabled()) {
            mContext.unregisterReceiver(mUdfpsReceiver);
        }
        mContext.getContentResolver().unregisterContentObserver(mScreenProtectorModeObserver);
        SharedPreferences sharedPreferences =
                ScreenProtectorSharedPreferenceUtils.getSharedPreferences(mContext);
        sharedPreferences.unregisterOnSharedPreferenceChangeListener(
                mSharedPreferenceChangeListener);
        sharedPreferences.edit().putInt(NOTIFICATION_RESPONSE, RESPONSE_NONE).apply();
    }

    private void getScreenProtectorDetectorService() {
        if (mDetectorService != null) {
            return;
        }
        IBinder binder = ServiceManager.getService(INTERFACE_NAME);
        if (binder == null) {
            Log.e(TAG, "Failed to get IScreenProtectorDetectorService despite being declared.");
            return;
        }
        mDetectorService = IScreenProtectorDetectorService.Stub.asInterface(binder);
        Log.i(TAG, "Service initialized - " + INTERFACE_NAME);
    }

    private void registerScreenProtectorDetectorLister() {
        if (mDetectorService == null) {
            return;
        }
        try {
            mDetectorService.registerListener(mListener);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to registerListener.", e);
        }
    }

    private void updateNotificationPreference() {
        boolean enabled =
                ScreenProtectorSharedPreferenceUtils.getSharedPreferences(mContext)
                        .getBoolean(NOTIFICATION_ENABLED, true);
        synchronized (mServiceLock) {
            try {
                mDetectorService.updateScreenProtectorNotificationPreference(enabled);
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to updateNotificationPreference.", e);
            }
        }
    }

    private void updateNotificationResponse() {
        byte response =
                (byte)
                        ScreenProtectorSharedPreferenceUtils.getSharedPreferences(mContext)
                                .getInt(NOTIFICATION_RESPONSE, RESPONSE_NONE);
        if (response == RESPONSE_NONE) {
            return;
        }
        Log.i(TAG, "updateNotificationResponse() response = " + response + ", status = " + mStatus);
        ScreenProtectorNotifierPacket packet = new ScreenProtectorNotifierPacket();
        packet.detectorStatus = mStatus;
        packet.response = response;
        synchronized (mServiceLock) {
            try {
                mDetectorService.updateNotifierPacket(packet);
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to updateNotifierPacket.", e);
            }
        }
    }

    private void updateScreenProtectorMode() {
        boolean enabled = isScreenProtectorModeEnabled();
        synchronized (mServiceLock) {
            try {
                mDetectorService.updateScreenProtectorMode(enabled);
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to updateScreenProtectorMode.", e);
            }
        }
    }

    private void onDetectorStatusUpdated(ScreenProtectorDetectorPacket packet) {
        boolean adaptiveTouchSensitivity = isAdaptiveTouchSensitivityEnabled();
        boolean screenProtectorMode = isScreenProtectorModeEnabled();
        String status = packet.status == STATUS_PRESENT ? "PRESENT" : "ABSENT";
        Log.i(
                TAG,
                "ATS="
                        + adaptiveTouchSensitivity
                        + ", SPM="
                        + screenProtectorMode
                        + ", SPD="
                        + status);
        if (adaptiveTouchSensitivity) {
            if (screenProtectorMode) {
                return;
            }
            if (packet.status == STATUS_ABSENT) {
                SystemProperties.set(PROP_TOUCH_SENSITIVITY_MODE, "0");
                Log.i(TAG, "AdaptiveTouchSensitivity set SPM to 0 (ABSENT)");
            } else if (packet.status == STATUS_PRESENT) {
                SystemProperties.set(PROP_TOUCH_SENSITIVITY_MODE, "1");
                Log.i(TAG, "AdaptiveTouchSensitivity set SPM to 1 (PRESENT)");
            }
            return;
        }
        if (!ScreenProtectorSharedPreferenceUtils.getSharedPreferences(mContext)
                .getBoolean(NOTIFICATION_ENABLED, true)) {
            Log.i(TAG, "Skip detector's packet due to notification disabled by user.");
            return;
        }
        if (isUdfpsScreenProtectorEnabled()) {
            long now = System.currentTimeMillis();
            long lastUdfpsEvent =
                    Math.max(
                            mUdfpsSpAttachTimestamp,
                            Math.max(mUdfpsSpStartTimestamp, mUdfpsSpEnrollStartTimestamp));
            if (lastUdfpsEvent > 0) {
                long elapsed = now - lastUdfpsEvent;
                if (elapsed < UDFPS_NOTIFICATION_TIMEOUT_MS) {
                    Log.i(TAG, "Skip notification before timeout " + elapsed + "ms");
                    return;
                }
            }
        }
        mStatus = packet.status;
        if (screenProtectorMode && mStatus == STATUS_ABSENT) {
            updateScreenProtectorNotification(NOTIFY_ID_ABSENT);
        } else if (!screenProtectorMode && mStatus == STATUS_PRESENT) {
            updateScreenProtectorNotification(NOTIFY_ID_PRESENT);
        }
    }

    private void onUdfpsBroadcast(String action) {
        long now = System.currentTimeMillis();
        boolean detached = false;
        long duration = 0;
        String event;
        if (action.equals(ACTION_UDFPS_SP_ATTACH)) {
            mUdfpsSpAttachTimestamp = now;
            event = "UDFPS_SP_ATTACH";
        } else if (action.equals(ACTION_UDFPS_SP_DETACH)) {
            duration = now - mUdfpsSpAttachTimestamp;
            mUdfpsSpAttachTimestamp = 0;
            mUdfpsSpStartTimestamp = 0;
            mUdfpsSpEnrollStartTimestamp = 0;
            detached = true;
            event = "UDFPS_SP_DETACH";
        } else if (action.equals(ACTION_UDFPS_SP_START)) {
            mUdfpsSpStartTimestamp = now;
            event = "UDFPS_SP_START";
        } else if (action.equals(ACTION_UDFPS_SP_STOP)) {
            duration = now - mUdfpsSpStartTimestamp;
            mUdfpsSpStartTimestamp = 0;
            event = "UDFPS_SP_STOP     ";
        } else if (action.equals(ACTION_UDFPS_ENROLL_START)) {
            mUdfpsSpEnrollStartTimestamp = now;
            event = "UDFPS_ENROLL_START";
        } else if (action.equals(ACTION_UDFPS_ENROLL_STOP)) {
            duration = now - mUdfpsSpEnrollStartTimestamp;
            mUdfpsSpEnrollStartTimestamp = 0;
            event = "UDFPS_ENROLL_STOP ";
        } else {
            event = "NONE";
        }
        String details = "";
        if (detached) {
            String config = SystemProperties.get(PROP_UDFPS_SCREEN_PROTECTOR_CONFIG);
            Log.i(TAG, "UDFPS Screen Protector config \"" + config + "\"");
            boolean udfpsScreenProtector =
                    !config.equals("") && !config.equals(UDFPS_SCREEN_PROTECTOR_CONFIG_NONE);
            boolean adaptiveTouchSensitivity = isAdaptiveTouchSensitivityEnabled();
            if (udfpsScreenProtector && !adaptiveTouchSensitivity) {
                updateScreenProtectorNotification(NOTIFY_ID_PRESENT);
            }
            details =
                    " (udfpsSp=" + udfpsScreenProtector + " ats=" + adaptiveTouchSensitivity + ")";
        }
        Log.i(
                TAG,
                "Received "
                        + event
                        + details
                        + " ("
                        + mUdfpsSpAttachTimestamp
                        + ","
                        + mUdfpsSpStartTimestamp
                        + ","
                        + mUdfpsSpEnrollStartTimestamp
                        + ","
                        + duration
                        + ")");
    }

    private void updateScreenProtectorNotification(int notifyId) {
        boolean v2 =
                mContext.getResources().getBoolean(R.bool.config_screen_protector_notification_v2);
        String title;
        String message;
        if (notifyId == NOTIFY_ID_PRESENT) {
            if (v2) {
                title = mContext.getString(R.string.screen_protector_v2_present_title);
                message = mContext.getString(R.string.screen_protector_v2_present_message);
            } else {
                title = mContext.getString(R.string.screen_protector_mode_title);
                message = mContext.getString(R.string.screen_protector_present_message);
            }
        } else if (notifyId == NOTIFY_ID_ABSENT) {
            if (v2) {
                title = mContext.getString(R.string.screen_protector_v2_absent_title);
                message = mContext.getString(R.string.screen_protector_v2_absent_message);
            } else {
                title = mContext.getString(R.string.screen_protector_mode_title);
                message = mContext.getString(R.string.screen_protector_absent_message);
            }
        } else {
            return;
        }
        Log.i(
                TAG,
                "Creating ScreenProtectorNotification: notifyID = "
                        + mNotifyId
                        + " -> "
                        + notifyId
                        + ".");
        if (mNotifyId != 0 && mNotifyId != notifyId) {
            mNotificationManager.cancelAsUser(TAG, mNotifyId, UserHandle.ALL);
        }
        mNotifyId = notifyId;

        Intent intent = new Intent(mContext, ScreenProtectorNotificationActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(ScreenProtectorNotificationActivity.EXTRA_NOTIFY_ID, notifyId);
        PendingIntent pendingIntent =
                PendingIntent.getActivityAsUser(
                        mContext,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE,
                        null,
                        UserHandle.CURRENT);
        NotificationChannel channel =
                new NotificationChannel(CHANNEL_ID, title, NotificationManager.IMPORTANCE_LOW);
        Notification.Builder builder =
                new Notification.Builder(mContext, CHANNEL_ID)
                        .setAutoCancel(true)
                        .setContentIntent(pendingIntent)
                        .setContentTitle(title)
                        .setContentText(message)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setSmallIcon(android.R.drawable.stat_sys_warning)
                        .setStyle(new Notification.BigTextStyle().bigText(message));
        Bundle extras = new Bundle();
        extras.putString(
                Notification.EXTRA_SUBSTITUTE_APP_NAME,
                mContext.getString(com.android.internal.R.string.notification_app_name_settings));
        builder.addExtras(extras);
        mNotificationManager.createNotificationChannel(channel);
        mNotificationManager.notifyAsUser(TAG, mNotifyId, builder.build(), UserHandle.ALL);
    }

    private boolean isUdfpsScreenProtectorEnabled() {
        return mContext.getResources().getBoolean(R.bool.config_screen_protector_notification_v2_1);
    }

    private boolean isAdaptiveTouchSensitivityEnabled() {
        return mContext.getResources().getBoolean(R.bool.config_adaptive_touch_sensitivity_enabled)
                && Settings.Secure.getInt(
                                mContext.getContentResolver(),
                                ADAPTIVE_TOUCH_SENSITIVITY_ENABLED,
                                1)
                        != 0;
    }

    private boolean isScreenProtectorModeEnabled() {
        return Settings.Secure.getInt(mContext.getContentResolver(), TOUCH_SENSITIVITY_ENABLED, 0)
                != 0;
    }
}
