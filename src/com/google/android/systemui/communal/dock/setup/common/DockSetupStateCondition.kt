/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.common

import android.database.ContentObserver
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.condition.Condition
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.communal.dock.dagger.DockModule
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupModule
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import javax.inject.Named
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope

/** Met while [Settings.Secure.DOCK_SETUP_STATE] equals the target state. */
class DockSetupStateCondition
@AssistedInject
constructor(
    @Application scope: CoroutineScope,
    @Main handler: Handler,
    private val secureSettings: SecureSettings,
    @Named(DockSetupModule.DOCK_SETUP_STATE) private val dockSetupState: Provider<Int>,
    @Assisted private val targetDockSetupState: Int,
    @Named(DockModule.MAIN_USER) private val mainUser: UserHandle?,
) : Condition(scope) {

    private val settingContentObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                updateCondition(dockSetupState.get() == targetDockSetupState)
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        updateCondition(dockSetupState.get() == targetDockSetupState)
        if (mainUser != null) {
            secureSettings.registerContentObserverForUserSync(
                Settings.Secure.DOCK_SETUP_STATE,
                settingContentObserver,
                UserHandle.myUserId(),
            )
        }
    }

    override fun stop() {
        secureSettings.unregisterContentObserverSync(settingContentObserver)
    }

    @AssistedFactory
    interface Factory {
        fun create(targetDockSetupState: Int): DockSetupStateCondition
    }
}
