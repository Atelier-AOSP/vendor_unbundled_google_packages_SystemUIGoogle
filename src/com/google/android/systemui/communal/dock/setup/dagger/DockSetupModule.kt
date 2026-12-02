/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.dagger

import android.accounts.AccountManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Resources
import android.os.UserHandle
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.condition.Condition
import com.android.systemui.shared.condition.Monitor
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.communal.dock.conditions.UserUnlockCondition
import com.google.android.systemui.communal.dock.setup.DockSetupCompletedCallback
import com.google.android.systemui.communal.dock.setup.common.DeviceProvisionedCondition
import com.google.android.systemui.communal.dock.setup.common.DockSetupStateCondition
import com.google.android.systemui.communal.dock.setup.common.OnlineCondition
import com.google.android.systemui.communal.dock.setup.common.TaskTrackerCondition
import com.google.android.systemui.communal.dock.setup.data.DockSetupRepository
import com.google.android.systemui.communal.dock.setup.data.DockSetupRepositoryImpl
import com.google.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import javax.inject.Named

/** Dock setup: the repository, its conditions and the setup service connection. */
@Module(subcomponents = [DockSetupServiceComponent::class])
interface DockSetupModule {
    @Binds fun bindDockSetupRepository(impl: DockSetupRepositoryImpl): DockSetupRepository

    @Binds
    @IntoSet
    @Named(DOCK_SETUP_CONDITIONS)
    fun bindUserUnlockCondition(condition: UserUnlockCondition): Condition

    @Binds
    @IntoSet
    @Named(DOCK_SETUP_CONDITIONS)
    fun bindOnlineCondition(condition: OnlineCondition): Condition

    @Binds
    @IntoSet
    @Named(DOCK_SETUP_CONDITIONS)
    fun bindTaskTrackerCondition(condition: TaskTrackerCondition): Condition

    @Binds
    @IntoSet
    @Named(DOCK_SETUP_CONDITIONS)
    fun bindDeviceProvisionedCondition(condition: DeviceProvisionedCondition): Condition

    companion object {
        // ??? The qualifier names aren't recoverable.
        const val DOCK_SETUP_CONDITIONS = "dock_setup_conditions"
        const val DOCK_SETUP_STATE = "dock_setup_state"
        const val DOCK_SETUP_ACCOUNT_TYPE = "dock_setup_account_type"
        const val DOCK_SETUP_COMPLETED_SUBSCRIPTION = "dock_setup_completed_subscription"
        const val DISALLOWED_COMPONENTS = "dock_setup_disallowed_components"

        @Provides
        @SysUISingleton
        fun provideAccountManager(context: Context): AccountManager = AccountManager.get(context)

        @Provides
        @Named(DOCK_SETUP_STATE)
        fun provideDockSetupState(secureSettings: SecureSettings): Int =
            secureSettings.getIntForUser(
                Settings.Secure.DOCK_SETUP_STATE,
                Settings.Secure.DOCK_SETUP_NOT_STARTED,
                UserHandle.USER_SYSTEM,
            )

        @Provides
        @Named(DOCK_SETUP_ACCOUNT_TYPE)
        fun provideDockSetupAccountType(@Main resources: Resources): String? =
            try {
                resources.getString(R.string.config_dock_setup_account_type)
            } catch (e: Resources.NotFoundException) {
                null
            }

        @Provides
        @Named(DISALLOWED_COMPONENTS)
        fun provideDisallowedComponents(@Main resources: Resources): Set<ComponentName?> =
            resources
                .getStringArray(R.array.config_dock_setup_disallowed_components)
                .map(ComponentName::unflattenFromString)
                .toSet()

        @Provides
        @Named(DOCK_SETUP_COMPLETED_SUBSCRIPTION)
        fun provideDockSetupCompletedSubscription(
            callback: DockSetupCompletedCallback,
            conditionFactory: DockSetupStateCondition.Factory,
        ): Monitor.Subscription =
            Monitor.Subscription.Builder(callback)
                .addCondition(conditionFactory.create(Settings.Secure.DOCK_SETUP_COMPLETED))
                .build()
    }
}
