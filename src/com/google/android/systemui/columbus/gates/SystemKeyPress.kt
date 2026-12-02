/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.view.KeyEvent
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.statusbar.CommandQueue
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.BLOCKING_SYSTEM_KEYS
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.TRANSIENT_GATE_DURATION
import dagger.Lazy
import javax.inject.Inject
import javax.inject.Named
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class SystemKeyPress
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    private val commandQueue: Lazy<CommandQueue>,
    @Named(TRANSIENT_GATE_DURATION) private val gateDuration: Long,
    @Named(BLOCKING_SYSTEM_KEYS) private val blockingKeys: Set<@JvmSuppressWildcards Int>,
) : Gate by delegate {
    private val mutex = Mutex()
    private val closeEvents = conflatedCallbackFlow {
        val listener =
            object : CommandQueue.Callbacks {
                override fun handleSystemKey(key: KeyEvent) {
                    if (key.keyCode in blockingKeys) {
                        trySend(Unit)
                    }
                }
            }
        commandQueue.get().addCallback(listener)
        awaitClose { commandQueue.get().removeCallback(listener) }
    }
    private var collectSystemKeyJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectSystemKeyJob == null) {
                    collectSystemKeyJob =
                        delegate.scope.launch(mainContext) {
                            closeEvents.collectLatest {
                                delegate.closeFor(gateDuration.milliseconds, "System key press")
                            }
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectSystemKeyJob?.cancel()
                collectSystemKeyJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
