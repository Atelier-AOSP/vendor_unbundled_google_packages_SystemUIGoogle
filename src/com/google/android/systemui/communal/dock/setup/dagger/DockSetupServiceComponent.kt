/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.dagger

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.IBinder
import android.os.Messenger
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.util.service.ObservableServiceConnection
import com.android.systemui.util.service.Observer
import com.android.systemui.util.service.PackageObserver
import com.android.systemui.util.service.PersistentConnectionManager
import com.android.systemui.util.service.dagger.ObservableServiceModule
import com.google.android.systemui.communal.dock.setup.DockSetupServiceWrapper
import com.google.android.systemui.res.R
import dagger.BindsInstance
import dagger.Module
import dagger.Provides
import dagger.Subcomponent
import javax.inject.Named

/** Creates the persistent connection to the dock setup service. */
@Subcomponent(
    modules =
        [ObservableServiceModule::class, DockSetupServiceComponent.DockSetupServiceModule::class]
)
interface DockSetupServiceComponent {
    @Subcomponent.Factory
    interface Factory {
        fun create(
            @BindsInstance callback: ObservableServiceConnection.Callback<DockSetupServiceWrapper>
        ): DockSetupServiceComponent
    }

    val connectionManager: PersistentConnectionManager<DockSetupServiceWrapper>

    @Module
    interface DockSetupServiceModule {
        companion object {
            private fun serviceComponent(resources: Resources): ComponentName? =
                ComponentName.unflattenFromString(
                    resources.getString(R.string.config_dock_setup_v2_service_component)
                )

            @Provides
            @Named(ObservableServiceModule.SERVICE_CONNECTION)
            fun providesConnection(
                connection: ObservableServiceConnection<DockSetupServiceWrapper>,
                callback: ObservableServiceConnection.Callback<DockSetupServiceWrapper>,
            ): ObservableServiceConnection<DockSetupServiceWrapper> {
                connection.addCallback(callback)
                return connection
            }

            @Provides
            fun providesTransformer():
                ObservableServiceConnection.ServiceTransformer<DockSetupServiceWrapper> =
                object : ObservableServiceConnection.ServiceTransformer<DockSetupServiceWrapper> {
                    override fun convert(service: IBinder): DockSetupServiceWrapper =
                        DockSetupServiceWrapper(Messenger(service))
                }

            @Provides
            fun providesIntent(@Main resources: Resources): Intent =
                Intent(Intent.ACTION_DOCK_EVENT).setComponent(serviceComponent(resources))

            @Provides
            @Named(ObservableServiceModule.OBSERVER)
            fun providesObserver(context: Context, @Main resources: Resources): Observer =
                PackageObserver(context, checkNotNull(serviceComponent(resources)))

            @Provides
            @Named(ObservableServiceModule.DUMPSYS_NAME)
            fun providesDumpsysName(): String = "DockSetupService"
        }
    }
}
