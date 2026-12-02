/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell.dagger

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
import dagger.BindsInstance
import dagger.Module
import dagger.Provides
import dagger.Subcomponent
import javax.inject.Named

/** Creates the persistent connection to the media shell (cast) service. */
@Subcomponent(
    modules = [ObservableServiceModule::class, MediaShellComponent.MediaShellModule::class]
)
interface MediaShellComponent {
    @Subcomponent.Factory
    interface Factory {
        fun create(
            @BindsInstance callback: ObservableServiceConnection.Callback<IBinder>
        ): MediaShellComponent
    }

    val connectionManager: PersistentConnectionManager<IBinder>

    @Module
    interface MediaShellModule {
        companion object {
            private fun serviceComponent(resources: Resources): ComponentName =
                ComponentName.unflattenFromString(
                    resources.getString(R.string.config_media_shell_service_component)
                ) ?: ComponentName("", "")

            // Stock adds and removes the callback around start() and stop() through the
            // manager's connection; r1's PersistentConnectionManager doesn't expose it, so the
            // callback is added once here, as AOSP's HomeControlsRemoteServiceComponent does.
            @Provides
            @Named(ObservableServiceModule.SERVICE_CONNECTION)
            fun providesConnection(
                connection: ObservableServiceConnection<IBinder>,
                callback: ObservableServiceConnection.Callback<IBinder>,
            ): ObservableServiceConnection<IBinder> {
                connection.addCallback(callback)
                return connection
            }

            @Provides
            fun providesTransformer(): ObservableServiceConnection.ServiceTransformer<IBinder> =
                ObservableServiceConnection.ServiceTransformer {
                    it
                }

            @Provides
            fun providesIntent(@Main resources: Resources): Intent =
                Intent(Intent.ACTION_DOCK_EVENT).setComponent(serviceComponent(resources))

            @Provides
            @Named(ObservableServiceModule.OBSERVER)
            fun providesObserver(context: Context, @Main resources: Resources): Observer =
                PackageObserver(context, serviceComponent(resources))

            @Provides
            @Named(ObservableServiceModule.DUMPSYS_NAME)
            fun providesDumpsysName(): String = "MediaShell"
        }
    }
}
