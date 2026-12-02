/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.plugin

import android.content.Context
import android.os.IBinder
import android.os.ServiceManager
import android.util.Log
import com.android.systemui.biometrics.plugins.AuthContextPlugins
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.AuthContextPlugin
import com.android.systemui.plugins.PluginLifecycleManager
import com.android.systemui.plugins.PluginListener
import com.android.systemui.plugins.PluginManager
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Loads the [AuthContextPlugin]s and hands them the IBiza HAL. */
@SysUISingleton
class AuthContextPluginsImpl
@Inject
constructor(
    private val pluginManager: PluginManager,
    @Background private val backgroundScope: CoroutineScope,
    @Main private val mainDispatcher: CoroutineDispatcher,
) : AuthContextPlugins {

    private val activated = AtomicBoolean(false)
    private val plugins = CopyOnWriteArrayList<AuthContextPlugin>()

    override fun activate() {
        if (activated.getAndSet(true)) {
            Log.e(TAG, "already activated")
            return
        }
        pluginManager.addPluginListener(
            object : PluginListener<AuthContextPlugin> {
                override fun onPluginLoaded(
                    plugin: AuthContextPlugin,
                    pluginContext: Context,
                    manager: PluginLifecycleManager<AuthContextPlugin>,
                ) {
                    backgroundScope.launch {
                        Log.i(TAG, "Load auth context plugin")
                        plugins.add(plugin)
                        plugin.activated(
                            object : AuthContextPlugin.Saucier {
                                override fun getSauce(flavor: String): IBinder? {
                                    Log.i(TAG, "saucy: $flavor")
                                    return if (flavor == IBIZA) {
                                        ServiceManager.waitForService(IBIZA_HAL_IDENTIFIER)
                                    } else {
                                        null
                                    }
                                }
                            }
                        )
                    }
                }

                override fun onPluginUnloaded(
                    plugin: AuthContextPlugin,
                    manager: PluginLifecycleManager<AuthContextPlugin>,
                ) {
                    backgroundScope.launch {
                        Log.i(TAG, "Unload auth context plugin")
                        plugins.remove(plugin)
                    }
                }
            },
            AuthContextPlugin::class.java,
            /* allowMultiple= */ false,
        )
    }

    override suspend fun use(block: (AuthContextPlugin) -> Unit) {
        plugins.forEach(block)
    }

    override fun useInBackground(runOnMain: Boolean, block: (AuthContextPlugin) -> Unit) {
        backgroundScope.launch {
            if (runOnMain) {
                withContext(mainDispatcher) { use(block) }
            } else {
                use(block)
            }
        }
    }

    private companion object {
        const val TAG = "AuthContextPluginsImpl"
        const val IBIZA = "ibiza"
        // Stock builds this from vendor.google.hardware.biometrics.ibiza.ISession.DESCRIPTOR;
        // that interface library is not in the tree and only its descriptor is used.
        const val IBIZA_HAL_IDENTIFIER = "vendor.google.hardware.biometrics.ibiza.ISession/default"
    }
}
