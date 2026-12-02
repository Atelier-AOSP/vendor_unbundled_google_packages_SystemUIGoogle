/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.content.IntentFilter
import android.os.PowerManager
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.utils.coroutines.flow.flatMapLatestConflated
import dagger.Lazy
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SysUISingleton
class PowerSaveMode
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @Background private val bgContext: CoroutineContext,
    private val powerManager: Lazy<PowerManager>,
    private val powerInteractor: Lazy<PowerInteractor>,
    broadcastDispatcher: BroadcastDispatcher,
) : Gate by delegate {
    private val mutex = Mutex()
    private val isBatterySaverEnabled =
        broadcastDispatcher
            .broadcastFlow(IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
            .onStart { emit(Unit) }
            .map { fetchIsBatterySaverEnabled() }
    private val stateChangeFlow =
        isBatterySaverEnabled.flatMapLatestConflated { batterySaverEnabled ->
            if (!batterySaverEnabled) {
                flowOf(Gate.State.Open())
            } else {
                powerInteractor.get().isInteractive.map { interactive ->
                    if (interactive) {
                        Gate.State.Open("Device is interactive")
                    } else {
                        Gate.State.Closed("Battery Saver enabled")
                    }
                }
            }
        }
    private var collectStateChangeJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectStateChangeJob == null) {
                    collectStateChangeJob =
                        delegate.scope.launch(mainContext) {
                            stateChangeFlow.collect(delegate::setState)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectStateChangeJob?.cancel()
                collectStateChangeJob = null
            }
        }
    }

    private suspend fun fetchIsBatterySaverEnabled(): Boolean =
        withContext(bgContext) {
            powerManager
                .get()
                .getPowerSaveState(PowerManager.ServiceType.OPTIONAL_SENSORS)
                ?.batterySaverEnabled == true
        }

    override fun toString(): String = delegate.description
}
