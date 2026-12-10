/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.coversheet;

import android.app.ActivityManager;
import android.app.WindowConfiguration;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import com.android.internal.logging.InstanceId;
import com.android.internal.logging.InstanceIdSequence;
import com.android.internal.logging.UiEventLogger;
import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.CoreStartable;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.shared.system.ActivityManagerWrapper;
import com.android.systemui.statusbar.policy.DeviceProvisionedController;
import com.android.systemui.user.domain.interactor.HeadlessSystemUserMode;
import com.android.systemui.util.settings.SystemSettings;

import javax.inject.Inject;

/**
 * Shows the "what's new" coversheet from GMS setup services (or Pixel Tips as a fallback) the first
 * time the user reaches the home screen after a build change.
 */
public class CoversheetService implements CoreStartable {
    private static final String TAG = "Coversheet";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private static final String COVERSHEET_ID = "coversheet_id";
    private static final String COVERSHEET_SUPPORT_MPR = "coversheet_support_mpr";
    private static final String ACTION_COVERSHEET_WELCOME =
            "com.google.android.gms.setupservices.COVERSHEET_WELCOME";
    private static final String GMS_PACKAGE = "com.google.android.gms";
    private static final String ACTION_COVERSHEET =
            "com.google.android.apps.tips.action.COVERSHEET";
    private static final String TIPS_PACKAGE = "com.google.android.apps.tips";
    private static final int INSTANCE_ID_MAX = 1 << 30;

    private final Context mContext;
    private final SystemSettings mSystemSettings;
    private final DeviceProvisionedController mDeviceProvisionedController;
    private final KeyguardUpdateMonitor mKeyguardUpdateMonitor;
    private final ActivityManagerWrapper mActivityManagerWrapper;
    private final HeadlessSystemUserMode mHeadlessSystemUserMode;
    private final UiEventLogger mLogger;
    private final InstanceId mInstanceId;
    private final String mBuildId;
    private boolean mKeyguardShowing;
    private boolean mUserUnlocked;

    private final KeyguardUpdateMonitorCallback mCallback =
            new KeyguardUpdateMonitorCallback() {
                @Override
                public void onKeyguardVisibilityChanged(boolean visible) {
                    if (DEBUG) {
                        Log.d(TAG, "onKeyguardVisibilityChanged");
                    }
                    mLogger.log(
                            CoversheetEvent.COVERSHEET_SERVICE_ON_KEYGUARD_VISIBILITY_CHANGED,
                            mInstanceId);
                    mKeyguardShowing = visible;
                    startCoversheetIfNeeded();
                }

                @Override
                public void onUserUnlocked() {
                    if (DEBUG) {
                        Log.d(TAG, "onUserUnlocked");
                    }
                    mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_ON_USER_UNLOCKED, mInstanceId);
                    mUserUnlocked = true;
                    startCoversheetIfNeeded();
                }
            };

    @Inject
    public CoversheetService(
            @Application Context context,
            SystemSettings systemSettings,
            DeviceProvisionedController deviceProvisionedController,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            ActivityManagerWrapper activityManagerWrapper,
            HeadlessSystemUserMode headlessSystemUserMode,
            UiEventLogger logger) {
        mContext = context;
        mSystemSettings = systemSettings;
        mDeviceProvisionedController = deviceProvisionedController;
        mKeyguardUpdateMonitor = keyguardUpdateMonitor;
        mActivityManagerWrapper = activityManagerWrapper;
        mHeadlessSystemUserMode = headlessSystemUserMode;
        mLogger = logger;
        mInstanceId = new InstanceIdSequence(INSTANCE_ID_MAX).newInstanceId();

        boolean supportMpr = mSystemSettings.getInt(COVERSHEET_SUPPORT_MPR, 0) == 1;
        Log.d(TAG, "isCoversheetSupportMpr: " + supportMpr);
        if (supportMpr) {
            mBuildId = Build.ID;
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_SUPPORT_MPR, mInstanceId);
        } else {
            mBuildId = Build.ID.split("\\.")[0];
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_NOT_SUPPORT_MPR, mInstanceId);
        }
    }

    @Override
    public void start() {
        if (!mDeviceProvisionedController.isDeviceProvisioned()) {
            if (DEBUG) {
                Log.d(TAG, "Store initial ID: " + mBuildId);
            }
            mSystemSettings.putString(COVERSHEET_ID, mBuildId);
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_NOT_DEVICE_PROVISIONED, mInstanceId);
            return;
        }

        if (mHeadlessSystemUserMode.isHeadlessSystemUserMode()) {
            if (DEBUG) {
                Log.d(TAG, "Skip coversheet in headless mode. Store initial ID: " + mBuildId);
            }
            mSystemSettings.putString(COVERSHEET_ID, mBuildId);
            return;
        }

        String lastBuildId = mSystemSettings.getString(COVERSHEET_ID);
        Log.d(TAG, "Rom update from " + lastBuildId + " to " + mBuildId);
        if (TextUtils.equals(mBuildId, lastBuildId)) {
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_ROM_NOT_CHANGE, mInstanceId);
            return;
        }
        mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_ROM_CHANGE, mInstanceId);
        if (DEBUG) {
            Log.d(TAG, "Register callback.");
        }
        mKeyguardUpdateMonitor.registerCallback(mCallback);
    }

    private void startCoversheetIfNeeded() {
        if (DEBUG) {
            Log.d(
                    TAG,
                    "mKeyguardShowing: " + mKeyguardShowing + ", mUserUnlocked: " + mUserUnlocked);
        }
        mLogger.log(
                mKeyguardShowing
                        ? CoversheetEvent.COVERSHEET_SERVICE_KEYGUARD_SHOWING
                        : CoversheetEvent.COVERSHEET_SERVICE_KEYGUARD_NOT_SHOWING,
                mInstanceId);
        mLogger.log(
                mUserUnlocked
                        ? CoversheetEvent.COVERSHEET_SERVICE_USER_UNLOCK
                        : CoversheetEvent.COVERSHEET_SERVICE_USER_NOT_UNLOCK,
                mInstanceId);
        if (mKeyguardShowing || !mUserUnlocked) {
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_KEYGUARD_NOT_UNLOCKED, mInstanceId);
            return;
        }
        mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_KEYGUARD_UNLOCKED, mInstanceId);

        ActivityManager.RunningTaskInfo runningTask = mActivityManagerWrapper.getRunningTask();
        if (runningTask == null) {
            Log.w(TAG, "Not able to get any running task");
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_NO_RUNNING_TASK, mInstanceId);
            return;
        }
        boolean isHomeTask =
                runningTask.configuration.windowConfiguration.getActivityType()
                        == WindowConfiguration.ACTIVITY_TYPE_HOME;
        if (DEBUG) {
            Log.d(TAG, "Going to home now? " + isHomeTask);
        }
        if (!isHomeTask) {
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_NOT_HOME_TASK, mInstanceId);
            return;
        }

        try {
            mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_START_COVERSHEET_WELCOME, mInstanceId);
            Intent intent = new Intent();
            intent.setAction(ACTION_COVERSHEET_WELCOME);
            intent.setPackage(GMS_PACKAGE);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (DEBUG) {
                Log.d(TAG, "start el-cap coversheet page: " + intent.toURI());
            }
            mContext.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "el-cap coversheet page was not found");
            mLogger.log(
                    CoversheetEvent.COVERSHEET_SERVICE_COVERSHEET_WELCOME_ACTIVITY_NOT_FOUND,
                    mInstanceId);
            try {
                mLogger.log(CoversheetEvent.COVERSHEET_SERVICE_START_COVERSHEET, mInstanceId);
                Intent intent = new Intent(ACTION_COVERSHEET);
                intent.setPackage(TIPS_PACKAGE);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                if (DEBUG) {
                    Log.d(TAG, "start coversheet: " + intent.toURI());
                }
                mContext.startActivity(intent);
            } catch (ActivityNotFoundException e2) {
                Log.w(TAG, "Coversheet was not found");
                mLogger.log(
                        CoversheetEvent.COVERSHEET_SERVICE_COVERSHEET_ACTIVITY_NOT_FOUND,
                        mInstanceId);
            }
        }
        mSystemSettings.putString(COVERSHEET_ID, mBuildId);
        mKeyguardUpdateMonitor.removeCallback(mCallback);
    }

    enum CoversheetEvent implements UiEventLogger.UiEventEnum {
        COVERSHEET_SERVICE_SUPPORT_MPR(2664),
        COVERSHEET_SERVICE_NOT_SUPPORT_MPR(2665),
        COVERSHEET_SERVICE_NOT_DEVICE_PROVISIONED(2666),
        COVERSHEET_SERVICE_ROM_CHANGE(2667),
        COVERSHEET_SERVICE_ROM_NOT_CHANGE(2668),
        COVERSHEET_SERVICE_ON_KEYGUARD_VISIBILITY_CHANGED(2669),
        COVERSHEET_SERVICE_ON_USER_UNLOCKED(2670),
        COVERSHEET_SERVICE_USER_UNLOCK(2671),
        COVERSHEET_SERVICE_USER_NOT_UNLOCK(2672),
        COVERSHEET_SERVICE_KEYGUARD_SHOWING(2673),
        COVERSHEET_SERVICE_KEYGUARD_NOT_SHOWING(2674),
        COVERSHEET_SERVICE_KEYGUARD_UNLOCKED(2675),
        COVERSHEET_SERVICE_KEYGUARD_NOT_UNLOCKED(2676),
        COVERSHEET_SERVICE_NO_RUNNING_TASK(2677),
        COVERSHEET_SERVICE_NOT_HOME_TASK(2678),
        COVERSHEET_SERVICE_START_COVERSHEET_WELCOME(2679),
        COVERSHEET_SERVICE_START_COVERSHEET(2680),
        COVERSHEET_SERVICE_COVERSHEET_WELCOME_ACTIVITY_NOT_FOUND(2681),
        COVERSHEET_SERVICE_COVERSHEET_ACTIVITY_NOT_FOUND(2682);

        private final int mId;

        CoversheetEvent(int id) {
            mId = id;
        }

        @Override
        public int getId() {
            return mId;
        }
    }
}
