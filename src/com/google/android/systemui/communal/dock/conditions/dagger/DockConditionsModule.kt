/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions.dagger

import android.content.res.Resources
import android.provider.Settings
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.communal.dock.dagger.DockModule
import dagger.Module
import dagger.Provides
import javax.inject.Named

/** Values the timeout-to-dock-user conditions read. */
@Module
interface DockConditionsModule {
    companion object {
        @Provides
        @Named(DockModule.TIMEOUT_TO_DOCK_USER_SETTING_DURATION)
        fun provideTimeoutToDockUserUserSettingDuration(
            secureSettings: SecureSettings,
            @Main resources: Resources,
            @Named(DockModule.USER_ID) userId: Int,
        ): Int =
            secureSettings.getIntForUser(
                Settings.Secure.TIMEOUT_TO_DOCK_USER,
                resources.getInteger(
                    com.android.systemui.res.R.integer.config_defaultDockUserTimeoutMs
                ),
                userId,
            )
    }
}
