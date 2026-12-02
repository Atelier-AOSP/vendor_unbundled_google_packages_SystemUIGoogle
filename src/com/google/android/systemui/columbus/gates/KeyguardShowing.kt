/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import dagger.Lazy
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class KeyguardShowing
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    private val keyguardTransitionInteractor: Lazy<KeyguardTransitionInteractor>,
) : Gate by delegate {
    private val mutex = Mutex()
    private var collectKeyguardJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectKeyguardJob == null) {
                    collectKeyguardJob =
                        delegate.scope.launch(mainContext) {
                            keyguardTransitionInteractor
                                .get()
                                .finishedKeyguardState
                                .collect(::onKeyguardStateChange)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectKeyguardJob?.cancel()
                collectKeyguardJob = null
            }
        }
    }

    private fun onKeyguardStateChange(keyguardState: KeyguardState) {
        val reason = "Keyguard is ${keyguardState.name}"
        delegate.setState(
            when (keyguardState) {
                KeyguardState.GONE,
                KeyguardState.UNDEFINED,
                KeyguardState.OCCLUDED -> Gate.State.Open(reason)
                else -> Gate.State.Closed(reason)
            }
        )
    }

    override fun toString(): String = delegate.description
}
