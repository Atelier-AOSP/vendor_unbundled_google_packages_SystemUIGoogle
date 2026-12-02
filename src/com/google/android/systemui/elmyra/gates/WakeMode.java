/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.Context;
import android.os.PowerManager;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.settings.SecureSettings;

import com.google.android.systemui.elmyra.UserContentObserver;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture while the screen is off, unless the user enabled waking with it. */
@SysUISingleton
public final class WakeMode extends PowerState {
    private final SecureSettings mSettings;
    private final UserContentObserver mSettingsObserver;
    private boolean mWakeSettingEnabled;

    @Inject
    public WakeMode(
            Context context,
            @Main Executor executor,
            PowerManager powerManager,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            SecureSettings secureSettings) {
        super(executor, powerManager, keyguardUpdateMonitor);
        mSettings = secureSettings;
        mSettingsObserver =
                new UserContentObserver(
                        context,
                        mSettings.getUriFor(Settings.Secure.ASSIST_GESTURE_WAKE_ENABLED),
                        uri -> updateWakeSetting(),
                        false);
    }

    @Override
    protected boolean isBlocked() {
        return !mWakeSettingEnabled && super.isBlocked();
    }

    // Like stock, this doesn't call super, so the PowerState callback is never registered.
    @Override
    protected void onActivate() {
        mWakeSettingEnabled = isWakeSettingEnabled();
        mSettingsObserver.activate();
    }

    @Override
    protected void onDeactivate() {
        mSettingsObserver.deactivate();
    }

    private boolean isWakeSettingEnabled() {
        return mSettings.getIntForUser(
                        Settings.Secure.ASSIST_GESTURE_WAKE_ENABLED, 1, UserHandle.USER_CURRENT)
                != 0;
    }

    private void updateWakeSetting() {
        boolean enabled = isWakeSettingEnabled();
        if (enabled != mWakeSettingEnabled) {
            mWakeSettingEnabled = enabled;
            notifyListener();
        }
    }

    @Override
    public String toString() {
        return super.toString() + " [mWakeSettingEnabled -> " + mWakeSettingEnabled + "]";
    }
}
