/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.dagger

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.dagger.qualifiers.SystemUser
import com.android.systemui.log.LogBuffer
import com.android.systemui.log.LogBufferFactory
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.log.table.TableLogBufferFactory
import com.android.systemui.settings.UserTracker
import com.android.systemui.shared.condition.Condition
import com.android.systemui.shared.condition.Monitor
import com.android.systemui.shared.condition.toCondition
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.communal.dock.callbacks.DockingAnimationCallback
import com.google.android.systemui.communal.dock.callbacks.ServiceBinderCallback
import com.google.android.systemui.communal.dock.callbacks.TimeoutToDockUserCallback
import com.google.android.systemui.communal.dock.callbacks.mediashell.MediaShellCallback
import com.google.android.systemui.communal.dock.callbacks.mediashell.MediaShellInfo
import com.google.android.systemui.communal.dock.callbacks.mediashell.MediaShellStatusBarView
import com.google.android.systemui.communal.dock.callbacks.mediashell.dagger.MediaShellComponent
import com.google.android.systemui.communal.dock.callbacks.nestdockmanagerservice.NestDockManagerServiceCallback
import com.google.android.systemui.communal.dock.callbacks.nestdockmanagerservice.dagger.NestDockManagerComponent
import com.google.android.systemui.communal.dock.conditions.OngoingCommunicationCondition
import com.google.android.systemui.communal.dock.conditions.TimeoutToDockUserFeatureCondition
import com.google.android.systemui.communal.dock.conditions.TimeoutToDockUserInactiveCondition
import com.google.android.systemui.communal.dock.conditions.TimeoutToDockUserMediaCondition
import com.google.android.systemui.communal.dock.conditions.TimeoutToDockUserSettingCondition
import com.google.android.systemui.communal.dock.conditions.TimeoutToDockUserSwitchAllowedCondition
import com.google.android.systemui.communal.dock.conditions.UserUnlockCondition
import com.google.android.systemui.communal.dock.data.DockRepository
import com.google.android.systemui.communal.dock.data.DockRepositoryImpl
import com.google.android.systemui.communal.dock.setup.common.OnlineCondition
import com.google.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import javax.inject.Named
import kotlinx.coroutines.CoroutineScope

/**
 * Tablet dock: the dock state, and the callbacks that run while docked (bound services, timeout to
 * the dock user, the Nest dock manager, the docking ripple and the media shell cast name).
 */
@Module(subcomponents = [MediaShellComponent::class, NestDockManagerComponent::class])
interface DockModule {
    @Binds fun bindDockRepository(impl: DockRepositoryImpl): DockRepository

    companion object {
        // ??? The qualifier names aren't recoverable.
        const val DOCK_LOG = "dock_log"
        const val DOCK_TABLE_LOG = "dock_table_log"
        const val DOCK_CONDITIONS = "dock_conditions"
        const val DOCK_CALLBACKS = "dock_callbacks"
        const val DOCK_SUBSCRIPTIONS = "dock_subscriptions"
        const val DOCK_CONDITIONS_MONITOR = "dock_conditions_monitor"
        const val TIMEOUT_TO_DOCK_USER_CONDITIONS = "timeout_to_dock_user_conditions"
        const val TIMEOUT_TO_DOCK_USER_SETTING_DURATION = "timeout_to_dock_user_setting_duration"
        const val UNLOCK_DOCKING_ONLINE_CONDITIONS = "unlock_docking_online_conditions"
        const val USER_ID = "dock_user_id_current"
        const val MAIN_USER = "dock_main_user"
        const val DOCK_USER_ID = "dock_user_id"
        const val DEVICE_NAME = "dock_device_name"
        const val DEVICE_NAME_URI = "dock_device_name_uri"
        const val STATUS_BAR_ITEM_VIEW = "dock_status_bar_item_view"

        @Provides
        @SysUISingleton
        @Named(DOCK_TABLE_LOG)
        fun provideDockTableLogger(factory: TableLogBufferFactory): TableLogBuffer =
            factory.create("DockTableLog", 100)

        @Provides
        @SysUISingleton
        @Named(DOCK_LOG)
        fun provideDockLogBuffer(factory: LogBufferFactory): LogBuffer =
            factory.create("DockLog", 50)

        @Provides
        @IntoSet
        @Named(DOCK_CONDITIONS)
        fun provideDockedCondition(
            dockRepository: DockRepository,
            @Application scope: CoroutineScope,
        ): Condition =
            // ??? R8 removed the start strategy; Monitor never reads it.
            dockRepository.docked.toCondition(scope, Condition.START_EAGERLY, initialValue = false)

        @Provides
        @Named(TIMEOUT_TO_DOCK_USER_CONDITIONS)
        fun provideTimeoutToDockUserConditions(
            featureCondition: TimeoutToDockUserFeatureCondition,
            settingCondition: TimeoutToDockUserSettingCondition,
            switchAllowedCondition: TimeoutToDockUserSwitchAllowedCondition,
            mediaCondition: TimeoutToDockUserMediaCondition,
            inactiveCondition: TimeoutToDockUserInactiveCondition,
            ongoingCommunicationCondition: OngoingCommunicationCondition,
        ): Set<Condition> =
            setOf(
                featureCondition,
                settingCondition,
                switchAllowedCondition,
                mediaCondition,
                inactiveCondition,
                ongoingCommunicationCondition,
            )

        @Provides
        @SysUISingleton
        @Named(UNLOCK_DOCKING_ONLINE_CONDITIONS)
        fun providesUnlockDockingOnlineConditions(
            @Named(DOCK_CONDITIONS) dockConditions: Set<@JvmSuppressWildcards Condition>,
            userUnlockCondition: UserUnlockCondition,
            onlineCondition: OnlineCondition,
        ): Set<Condition> =
            LinkedHashSet<Condition>().apply {
                addAll(dockConditions)
                add(userUnlockCondition)
                add(onlineCondition)
            }

        @Provides
        @Named(TIMEOUT_TO_DOCK_USER_SETTING_DURATION)
        fun provideTimeoutToDockUserUserSettingDuration(
            secureSettings: SecureSettings,
            @Main resources: Resources,
            @Named(USER_ID) userId: Int,
        ): Int =
            secureSettings.getIntForUser(
                Settings.Secure.TIMEOUT_TO_DOCK_USER,
                resources.getInteger(
                    com.android.systemui.res.R.integer.config_defaultDockUserTimeoutMs
                ),
                userId,
            )

        @Provides
        @Named(USER_ID)
        fun provideUserId(userTracker: UserTracker): Int = userTracker.userId

        @Provides
        @Named(MAIN_USER)
        fun provideMainUser(context: Context): UserHandle? =
            checkNotNull(context.getSystemService(UserManager::class.java)).mainUser

        @Provides
        @Named(DOCK_USER_ID)
        fun provideDockUserId(@Named(MAIN_USER) mainUser: UserHandle?): Int =
            mainUser?.identifier ?: UserHandle.USER_SYSTEM

        @Provides
        @Named(DOCK_CALLBACKS)
        fun provideDockCallbacks(
            @Main resources: Resources,
            timeoutToDockUserCallback: TimeoutToDockUserCallback,
            nestDockManagerServiceCallback: NestDockManagerServiceCallback,
            dockingAnimationCallback: DockingAnimationCallback,
            serviceBinderCallbackFactory: ServiceBinderCallback.Factory,
        ): Set<Monitor.Callback> {
            val callbacks = LinkedHashSet<Monitor.Callback>()
            for (component in resources.getStringArray(R.array.config_dock_bound_components)) {
                val intent =
                    Intent(Intent.ACTION_DOCK_EVENT)
                        .setComponent(ComponentName.unflattenFromString(component))
                callbacks.add(serviceBinderCallbackFactory.create(intent))
            }
            callbacks.addAll(
                listOf(
                    timeoutToDockUserCallback,
                    nestDockManagerServiceCallback,
                    dockingAnimationCallback,
                )
            )
            return callbacks
        }

        @Provides
        @IntoSet
        @Named(DOCK_SUBSCRIPTIONS)
        fun provideMediaShellSubscription(
            mediaShellCallback: MediaShellCallback,
            @Named(UNLOCK_DOCKING_ONLINE_CONDITIONS)
            conditions: Set<@JvmSuppressWildcards Condition>,
        ): Monitor.Subscription =
            Monitor.Subscription.Builder(mediaShellCallback).addConditions(conditions).build()

        @Provides
        @Named(DOCK_CONDITIONS_MONITOR)
        fun provideConditionsMonitor(
            @SystemUser monitor: Monitor,
            @Named(DOCK_CONDITIONS) dockConditions: Set<@JvmSuppressWildcards Condition>,
            @Named(DOCK_CALLBACKS) callbacks: Set<@JvmSuppressWildcards Monitor.Callback>,
            @Named(DOCK_SUBSCRIPTIONS)
            subscriptions: Set<@JvmSuppressWildcards Monitor.Subscription>,
        ): Monitor {
            for (callback in callbacks) {
                monitor.addSubscription(
                    Monitor.Subscription.Builder(callback).addConditions(dockConditions).build()
                )
            }
            for (subscription in subscriptions) {
                monitor.addSubscription(subscription)
            }
            return monitor
        }

        @Provides
        @Named(DEVICE_NAME)
        fun providesDeviceName(context: Context): String =
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)

        @Provides
        @Named(DEVICE_NAME_URI)
        fun providesDeviceNameUri(): Uri = Settings.Global.getUriFor(Settings.Global.DEVICE_NAME)

        @Provides
        @Named(STATUS_BAR_ITEM_VIEW)
        fun providesStatusBarItemView(
            layoutInflater: LayoutInflater,
            mediaShellInfo: MediaShellInfo,
        ): View =
            (layoutInflater.inflate(R.layout.media_shell_status_bar_item, null)
                    as MediaShellStatusBarView)
                .apply { setMediaShellInfo(mediaShellInfo) }
    }
}
