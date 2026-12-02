/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.util

import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.columbus.gates.Gate
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DefaultListenableDelegate
@Inject
constructor(
    @Application private val scope: CoroutineScope,
    @Main private val mainContext: CoroutineContext,
) : Listenable {
    lateinit var host: Gate
    private val mutex = Mutex()
    private val listeners = mutableMapOf<Listenable.Listener, FlowListener<Gate.State>>()

    override fun registerListener(listener: Listenable.Listener) {
        scope.launch(mainContext) {
            mutex.withLock {
                listeners.computeIfAbsent(listener) {
                    FlowListener<Gate.State>(scope, mainContext) { listener.onChange(host) }
                        .apply { startListeningTo(host.state.drop(1)) }
                }
            }
        }
    }

    override fun unregisterListener(listener: Listenable.Listener) {
        scope.launch(mainContext) { mutex.withLock { listeners.remove(listener)?.stopListening() } }
    }
}
