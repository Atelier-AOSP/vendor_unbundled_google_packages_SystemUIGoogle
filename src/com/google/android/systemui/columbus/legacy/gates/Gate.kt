/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.gates

import com.android.app.tracing.coroutines.runBlockingTraced as runBlocking
import com.google.android.systemui.columbus.gates.Gate as FlowGate
import com.google.android.systemui.columbus.gates.GateCompat
import com.google.android.systemui.columbus.gates.GateCompatState
import com.google.android.systemui.columbus.util.Listenable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

abstract class Gate : GateCompat {
    protected val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
    private val mainPostDispatcher: CoroutineDispatcher = Dispatchers.Main
    protected val coroutineScope = CoroutineScope(mainDispatcher)
    private val listeners = mutableSetOf<Listenable.Listener>()
    private var active = false
    private var isBlocked = false
    private val gateCompatState = GateCompatState()

    override val state: StateFlow<FlowGate.State> by gateCompatState

    override fun isActive(): Boolean = runBlocking(context = mainDispatcher) { active }

    override fun isBlocking(): Boolean =
        runBlocking(context = mainDispatcher) { active && isBlocked }

    protected abstract fun onActivate()

    protected abstract fun onDeactivate()

    override fun registerListener(listener: Listenable.Listener) {
        coroutineScope.launch {
            listeners.add(listener)
            if (!active && listeners.isNotEmpty()) {
                active = true
                onActivate()
            }
        }
    }

    override fun unregisterListener(listener: Listenable.Listener) {
        coroutineScope.launch {
            listeners.remove(listener)
            if (active && listeners.isEmpty()) {
                active = false
                onDeactivate()
            }
        }
    }

    protected fun setBlocking(blocking: Boolean) {
        coroutineScope.launch {
            if (isBlocked != blocking) {
                isBlocked = blocking
                gateCompatState.state.value =
                    if (blocking) FlowGate.State.Closed("Legacy Gate") else FlowGate.State.Open()
                if (active) {
                    listeners.toSet().forEach {
                        launch(mainPostDispatcher) { it.onChange(this@Gate) }
                    }
                }
            }
        }
    }

    override fun toString(): String = javaClass.simpleName
}
