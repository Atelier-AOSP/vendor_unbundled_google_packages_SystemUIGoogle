/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.power.domain.interactor.PowerInteractor
import dagger.Lazy
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class DeviceNotInteractive
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    private val powerInteractor: Lazy<PowerInteractor>,
) : Gate by delegate {
    private val mutex = Mutex()
    private var collectIsInteractiveJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectIsInteractiveJob == null) {
                    collectIsInteractiveJob =
                        delegate.scope.launch(mainContext) {
                            powerInteractor.get().isInteractive.collect { interactive ->
                                delegate.setState(
                                    if (interactive) Gate.State.Open()
                                    else Gate.State.Closed("Device not interactive")
                                )
                            }
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectIsInteractiveJob?.cancel()
                collectIsInteractiveJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
