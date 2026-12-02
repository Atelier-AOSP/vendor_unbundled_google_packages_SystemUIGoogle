/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.nestdockmanagerservice.dagger

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.IBinder
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.util.service.ObservableServiceConnection
import com.android.systemui.util.service.Observer
import com.android.systemui.util.service.PackageObserver
import com.android.systemui.util.service.PersistentConnectionManager
import com.android.systemui.util.service.dagger.ObservableServiceModule
import com.google.android.systemui.res.R
import dagger.Module
import dagger.Provides
import dagger.Subcomponent
import javax.inject.Named

/** Creates the persistent connection to the Nest dock manager service. */
@Subcomponent(
    modules =
        [ObservableServiceModule::class, NestDockManagerComponent.NestDockManagerModule::class]
)
interface NestDockManagerComponent {
    @Subcomponent.Factory
    interface Factory {
        fun create(): NestDockManagerComponent
    }

    val connectionManager: PersistentConnectionManager<IBinder>

    @Module
    interface NestDockManagerModule {
        companion object {
            private const val ACTION_SYS_UI_CONNECT =
                "com.google.android.apps.nest.dockmanager.ACTION_SYS_UI_CONNECT"

            private fun serviceComponent(resources: Resources): ComponentName =
                ComponentName.unflattenFromString(
                    resources.getString(R.string.config_nest_dock_manager_service_component)
                ) ?: ComponentName("", "")

            @Provides
            @Named(ObservableServiceModule.SERVICE_CONNECTION)
            fun providesConnection(
                connection: ObservableServiceConnection<IBinder>
            ): ObservableServiceConnection<IBinder> = connection

            @Provides
            fun providesTransformer(): ObservableServiceConnection.ServiceTransformer<IBinder> =
                ObservableServiceConnection.ServiceTransformer {
                    it
                }

            @Provides
            fun providesIntent(@Main resources: Resources): Intent =
                Intent(ACTION_SYS_UI_CONNECT).setComponent(serviceComponent(resources))

            @Provides
            @Named(ObservableServiceModule.OBSERVER)
            fun providesObserver(context: Context, @Main resources: Resources): Observer =
                PackageObserver(context, serviceComponent(resources))

            @Provides
            @Named(ObservableServiceModule.DUMPSYS_NAME)
            fun providesDumpsysName(): String = "NestDockManager"
        }
    }
}
