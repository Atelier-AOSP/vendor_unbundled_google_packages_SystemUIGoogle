/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.statusbar.policy.DeviceProvisionedController;

import com.google.android.systemui.elmyra.actions.SettingsAction;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture until the device and user are set up, except for the settings action. */
@SysUISingleton
public final class SetupWizard extends Gate {
    private final SettingsAction mSettingsAction;
    private final DeviceProvisionedController mProvisionedController;
    private boolean mSetupComplete;

    private final DeviceProvisionedController.DeviceProvisionedListener mProvisionedListener =
            new DeviceProvisionedController.DeviceProvisionedListener() {
                @Override
                public void onDeviceProvisionedChanged() {
                    updateSetupComplete();
                }

                @Override
                public void onUserSetupChanged() {
                    updateSetupComplete();
                }
            };

    @Inject
    public SetupWizard(
            @Main Executor executor,
            DeviceProvisionedController provisionedController,
            SettingsAction settingsAction) {
        super(executor);
        mSettingsAction = settingsAction;
        mProvisionedController = provisionedController;
    }

    @Override
    protected boolean isBlocked() {
        if (mSettingsAction.isAvailable()) {
            return false;
        }
        return !mSetupComplete;
    }

    @Override
    protected void onActivate() {
        mSetupComplete = isSetupComplete();
        mProvisionedController.addCallback(mProvisionedListener);
    }

    @Override
    protected void onDeactivate() {
        mProvisionedController.removeCallback(mProvisionedListener);
    }

    private boolean isSetupComplete() {
        return mProvisionedController.isDeviceProvisioned()
                && mProvisionedController.isCurrentUserSetup();
    }

    private void updateSetupComplete() {
        boolean setupComplete = isSetupComplete();
        if (setupComplete != mSetupComplete) {
            mSetupComplete = setupComplete;
            notifyListener();
        }
    }

    @Override
    public String toString() {
        return super.toString()
                + " [isDeviceProvisioned -> "
                + mProvisionedController.isDeviceProvisioned()
                + "; isCurrentUserSetup -> "
                + mProvisionedController.isCurrentUserSetup()
                + "]";
    }
}
