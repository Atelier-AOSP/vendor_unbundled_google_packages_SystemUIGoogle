/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.utils.coroutines.flow.flatMapLatestConflated
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class KeyguardProximity
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @KeyguardShowingGate keyguardShowing: GateCompat,
    @ProximityNearGate private val proximityNear: GateCompat,
) : Gate by delegate {
    private val mutex = Mutex()
    private val proximityOnKeyguard =
        keyguardShowing.state.flatMapLatestConflated { keyguardState ->
            if (keyguardState is Gate.State.Open) {
                flowOf(Gate.State.Open())
            } else {
                proximityNear.state.map { proximityState ->
                    if (proximityState is Gate.State.Closed) {
                        Gate.State.Closed("Proximity on lockscreen")
                    } else {
                        Gate.State.Open()
                    }
                }
            }
        }
    private var collectProximityOnKeyguardJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectProximityOnKeyguardJob == null) {
                    collectProximityOnKeyguardJob =
                        delegate.scope.launch(mainContext) {
                            proximityOnKeyguard.collect(delegate::setState)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectProximityOnKeyguardJob?.cancel()
                collectProximityOnKeyguardJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
