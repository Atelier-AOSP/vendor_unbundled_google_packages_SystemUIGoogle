/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shade.ShadeController;

import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Forwards the gesture to the Settings gesture page and its training flow. */
@SysUISingleton
public final class SettingsAction extends ServiceAction {
    private final String mSettingsPackageName;
    private final ShadeController mShadeController;
    private final LaunchOpa mLaunchOpa;

    @Inject
    public SettingsAction(
            Context context,
            @Main Executor executor,
            ShadeController shadeController,
            LaunchOpa launchOpa) {
        super(context, executor, null);
        mSettingsPackageName = context.getResources().getString(R.string.settings_app_package_name);
        mShadeController = shadeController;
        mLaunchOpa = launchOpa;
    }

    @Override
    protected boolean checkSupportedCaller() {
        return isCallingPackage(mSettingsPackageName);
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mShadeController.cancelExpansionAndCollapseShade();
        super.onTrigger(detectionProperties);
    }

    @Override
    protected void triggerAction() {
        if (mLaunchOpa.isAvailable()) {
            mLaunchOpa.launchOpa(0);
        }
    }
}
