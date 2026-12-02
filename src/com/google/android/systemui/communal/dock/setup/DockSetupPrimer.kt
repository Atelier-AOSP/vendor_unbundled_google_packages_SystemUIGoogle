/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup

import android.content.res.Resources
import android.os.Message
import android.util.Log
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.dagger.qualifiers.SystemUser
import com.android.systemui.shared.condition.Monitor
import com.android.systemui.util.condition.ConditionalCoreStartable
import com.android.systemui.util.service.ObservableServiceConnection
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupModule
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupServiceComponent
import com.google.android.systemui.communal.dock.setup.data.DockSetupRepository
import com.google.android.systemui.res.R
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connects to the dock setup service while it has work to do, prompts for dock setup when the
 * repository asks for it, and forwards the notification and app update pause states.
 */
@SysUISingleton
class DockSetupPrimer
@Inject
constructor(
    @SystemUser private val monitor: Monitor,
    @Named(DockSetupModule.DOCK_SETUP_COMPLETED_SUBSCRIPTION)
    private val dockSetupCompletedSubscription: Monitor.Subscription,
    private val repository: DockSetupRepository,
    @Application private val applicationScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    private val serviceFactory: DockSetupServiceComponent.Factory,
    @Main resources: Resources,
) : ConditionalCoreStartable(monitor) {

    private val dockSetupDelayMs = resources.getInteger(R.integer.config_dock_setup_delay_ms)

    private val dockSetupService: StateFlow<DockSetupServiceWrapper?> =
        combine(repository.setupType, repository.showNotification, repository.pauseAppUpdates) {
                setupType,
                showNotification,
                pauseAppUpdates ->
                pauseAppUpdates ||
                    showNotification ||
                    setupType != DockSetupRepository.SetupType.NONE
            }
            .distinctUntilChanged()
            .flatMapLatest { needsService ->
                if (needsService) connectToService() else flowOf(null)
            }
            .stateIn(applicationScope, SharingStarted.Lazily, null)

    override fun onStart() {
        monitor.addSubscription(dockSetupCompletedSubscription)
        applicationScope.launch {
            launch { showPromptWhenNeeded() }
            combine(repository.showNotification, dockSetupService) { show, serviceWrapper ->
                    withContext(backgroundDispatcher) {
                        serviceWrapper?.callThroughService(
                            Message.obtain(null, MSG_SHOW_NOTIFICATION, if (show) 1 else 0, 0)
                        )
                    }
                }
                .launchIn(applicationScope)
            combine(repository.pauseAppUpdates, dockSetupService) { pause, serviceWrapper ->
                    withContext(backgroundDispatcher) {
                        serviceWrapper?.callThroughService(
                            Message.obtain(null, MSG_PAUSE_APP_UPDATES, if (pause) 1 else 0, 0)
                        )
                    }
                }
                .launchIn(applicationScope)
        }
    }

    private suspend fun showPromptWhenNeeded() {
        withContext(backgroundDispatcher) {
            repository.setupType
                .filter { it != DockSetupRepository.SetupType.NONE }
                .collectLatest { setupType ->
                    delay(dockSetupDelayMs.toLong())
                    val serviceWrapper = dockSetupService.filterNotNull().cancellable().first()
                    serviceWrapper.callThroughService(
                        Message.obtain(null, MSG_START_SETUP, setupType.intType, 0)
                    )
                }
        }
    }

    private fun connectToService(): Flow<DockSetupServiceWrapper?> = conflatedCallbackFlow {
        val callback =
            object : ObservableServiceConnection.Callback<DockSetupServiceWrapper> {
                override fun onConnected(
                    connection: ObservableServiceConnection<DockSetupServiceWrapper>,
                    proxy: DockSetupServiceWrapper,
                ) {
                    if (DEBUG) Log.d(TAG, "service connected")
                    trySendWithFailureLogging(proxy, TAG, "service connected")
                }

                override fun onDisconnected(
                    connection: ObservableServiceConnection<DockSetupServiceWrapper>,
                    reason: Int,
                ) {
                    if (DEBUG) Log.d(TAG, "service disconnected with reason $reason")
                    trySendWithFailureLogging(null, TAG, "service disconnected")
                }
            }
        val connectionManager = serviceFactory.create(callback).connectionManager
        connectionManager.start()
        awaitClose { connectionManager.stop() }
    }

    private companion object {
        const val TAG = "DockSetupPrimer"
        val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

        // ??? The message names aren't recoverable; the values are stock's.
        const val MSG_START_SETUP = 1
        const val MSG_SHOW_NOTIFICATION = 2
        const val MSG_PAUSE_APP_UPDATES = 3
    }
}
