/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.util.sensors.ProximitySensor
import com.android.systemui.util.sensors.ThresholdSensor
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import dagger.Lazy
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class ProximityNear
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    proximitySensor: Lazy<ProximitySensor>,
) : Gate by delegate {
    private val mutex = Mutex()
    private val proximityFlow = conflatedCallbackFlow {
        val listener = ThresholdSensor.Listener { trySend(proximitySensor.get().isNear) }
        proximitySensor.get().register(listener)
        send(proximitySensor.get().isNear)
        awaitClose { proximitySensor.get().unregister(listener) }
    }
    private var collectProximityJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectProximityJob == null) {
                    collectProximityJob =
                        delegate.scope.launch(mainContext) {
                            proximityFlow.collect(::onProximityChange)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectProximityJob?.cancel()
                collectProximityJob = null
            }
        }
    }

    private fun onProximityChange(isNear: Boolean?) {
        delegate.setState(
            when (isNear) {
                true -> Gate.State.Closed("Proximity near")
                false -> Gate.State.Open()
                null -> Gate.State.Open("No proximity info")
            }
        )
    }

    override fun toString(): String = delegate.description
}
