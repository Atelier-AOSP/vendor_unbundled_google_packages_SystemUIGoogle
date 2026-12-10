/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.actions

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.systemui.columbus.actions.Action as FlowAction
import com.google.android.systemui.columbus.actions.ActionCompatState
import com.google.android.systemui.columbus.legacy.sensors.GestureSensor
import com.google.android.systemui.columbus.util.Listenable
import com.google.android.systemui.columbus.util.Stateful
import java.util.concurrent.Executor
import kotlinx.coroutines.flow.StateFlow

abstract class Action(protected val context: Context, private val executor: Executor?) :
    Stateful<FlowAction.State>, Listenable {
    private val actionCompatState = ActionCompatState()
    override val state: StateFlow<FlowAction.State> by actionCompatState
    private val listeners = mutableSetOf<Listenable.Listener>()
    private val handler = Handler(Looper.getMainLooper())

    var isAvailable = true
        private set

    open val availableOnLockscreen: Boolean
        get() = false

    open val availableOnScreenOff: Boolean
        get() = false

    abstract val tag: String

    protected abstract fun onTrigger(detectionProperties: GestureSensor.DetectionProperties?)

    open fun onGestureDetected(
        flags: Int,
        detectionProperties: GestureSensor.DetectionProperties?,
    ) {
        updateFeedbackEffects(flags, detectionProperties)
        if (flags == 1) {
            Log.i(tag, "Triggering")
            executeOnTrigger(detectionProperties)
        }
    }

    open fun executeOnTrigger(detectionProperties: GestureSensor.DetectionProperties?) {
        if (executor == null) {
            onTrigger(detectionProperties)
        } else {
            executor.execute { onTrigger(detectionProperties) }
        }
    }

    open fun updateFeedbackEffects(
        flags: Int,
        detectionProperties: GestureSensor.DetectionProperties?,
    ) {}

    protected fun setAvailable(available: Boolean) {
        if (isAvailable == available) return
        isAvailable = available
        actionCompatState.state.value =
            if (available) FlowAction.State.Available() else FlowAction.State.Unavailable()
        listeners.toSet().forEach { handler.post { it.onChange(this) } }
        if (!isAvailable) {
            handler.post { updateFeedbackEffects(0, null) }
        }
    }

    override fun registerListener(listener: Listenable.Listener) {
        listeners.add(listener)
    }

    override fun unregisterListener(listener: Listenable.Listener) {
        listeners.remove(listener)
    }

    override fun toString(): String = javaClass.simpleName
}
