/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;
import android.os.UserManager;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shade.ShadeController;

import com.google.android.systemui.elmyra.gates.Gate;
import com.google.android.systemui.elmyra.gates.KeyguardDeferredSetup;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.Collections;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Opens the gesture training in Settings until the deferred setup is done. */
@SysUISingleton
public final class SetupWizardAction extends Action {
    private static final String ASSIST_GESTURE_TRAINING =
            "com.google.android.settings.ASSIST_GESTURE_TRAINING";

    private final Context mContext;
    private final String mSettingsPackageName;
    private final SettingsAction mSettingsAction;
    private final LaunchOpa mLaunchOpa;
    private final ShadeController mShadeController;
    private boolean mDeviceInDemoMode;
    private boolean mUserCompletedSuw;

    private final KeyguardUpdateMonitorCallback mUserSwitchCallback =
            new KeyguardUpdateMonitorCallback() {
                @Override
                public void onUserSwitching(int userId) {
                    mDeviceInDemoMode = UserManager.isDeviceInDemoMode(mContext);
                    notifyListener();
                }
            };

    private final Gate.Listener mKeyguardDeferredSetupListener =
            gate -> {
                mUserCompletedSuw = ((KeyguardDeferredSetup) gate).isSuwComplete();
                notifyListener();
            };

    @Inject
    public SetupWizardAction(
            @Application Context context,
            @Main Executor executor,
            SettingsAction settingsAction,
            LaunchOpa launchOpa,
            KeyguardDeferredSetup.Factory keyguardDeferredSetupFactory,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            ShadeController shadeController) {
        super(executor, null);
        mContext = context;
        mSettingsPackageName = context.getResources().getString(R.string.settings_app_package_name);
        mSettingsAction = settingsAction;
        mLaunchOpa = launchOpa;
        mShadeController = shadeController;
        keyguardUpdateMonitor.registerCallback(mUserSwitchCallback);
        KeyguardDeferredSetup keyguardDeferredSetup =
                keyguardDeferredSetupFactory.create(Collections.emptySet());
        keyguardDeferredSetup.activate();
        keyguardDeferredSetup.setListener(mKeyguardDeferredSetupListener);
        mUserCompletedSuw = keyguardDeferredSetup.isSuwComplete();
    }

    @Override
    public boolean isAvailable() {
        return !mDeviceInDemoMode
                && mLaunchOpa.isAvailable()
                && !mUserCompletedSuw
                && !mSettingsAction.isAvailable();
    }

    @Override
    public void onProgress(float progress, int stage) {
        updateFeedbackEffects(progress, stage);
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mShadeController.cancelExpansionAndCollapseShade();
        triggerFeedbackEffects(detectionProperties);
        if (!mUserCompletedSuw && !mSettingsAction.isAvailable()) {
            Intent intent = new Intent();
            intent.setAction(ASSIST_GESTURE_TRAINING);
            intent.setPackage(mSettingsPackageName);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            mContext.startActivityAsUser(intent, UserHandle.of(UserHandle.USER_CURRENT));
        }
    }

    @Override
    protected void triggerFeedbackEffects(GestureSensor.DetectionProperties detectionProperties) {
        super.triggerFeedbackEffects(detectionProperties);
        mLaunchOpa.triggerFeedbackEffects(detectionProperties);
    }

    @Override
    protected void updateFeedbackEffects(float progress, int stage) {
        super.updateFeedbackEffects(progress, stage);
        mLaunchOpa.updateFeedbackEffects(progress, stage);
    }
}
