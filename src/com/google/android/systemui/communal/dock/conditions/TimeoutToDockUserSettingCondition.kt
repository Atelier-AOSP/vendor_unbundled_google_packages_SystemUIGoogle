/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.database.ContentObserver
import android.os.Handler
import android.provider.Settings
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.condition.Condition
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.communal.dock.dagger.DockModule
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope

/** Met while the user set a positive timeout for switching to the dock user. */
class TimeoutToDockUserSettingCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    @Main handler: Handler,
    private val secureSettings: SecureSettings,
    @Named(DockModule.TIMEOUT_TO_DOCK_USER_SETTING_DURATION)
    private val timeoutDurationSettingProvider: Provider<Int>,
    @Named(DockModule.USER_ID) private val userIdProvider: Provider<Int>,
) : Condition(scope) {

    private val settingContentObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                updateCondition(timeoutDurationSettingProvider.get() > 0)
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        settingContentObserver.onChange(true)
        secureSettings.registerContentObserverForUserSync(
            Settings.Secure.TIMEOUT_TO_DOCK_USER,
            settingContentObserver,
            userIdProvider.get(),
        )
    }

    override fun stop() {
        secureSettings.unregisterContentObserverSync(settingContentObserver)
    }
}
