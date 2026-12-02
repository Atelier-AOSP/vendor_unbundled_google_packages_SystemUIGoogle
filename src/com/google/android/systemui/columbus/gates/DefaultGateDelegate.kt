/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.columbus.util.DefaultListenableDelegate
import com.google.android.systemui.columbus.util.DefaultStatefulDelegate
import com.google.android.systemui.columbus.util.Listenable
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shared implementation of [Gate]: holds the state, notifies listeners and calls the host's
 * activation callbacks while the state is being observed.
 */
class DefaultGateDelegate
@Inject
constructor(
    @Application val scope: CoroutineScope,
    @Main private val mainContext: CoroutineContext,
    private val statefulDelegate: DefaultStatefulDelegate<Gate.State>,
    private val listenableDelegate: DefaultListenableDelegate,
) : Gate, Listenable by listenableDelegate {
    private lateinit var tag: String
    private lateinit var onActivationChange: (Boolean) -> Unit
    private val mutex = Mutex()
    override val state: StateFlow<Gate.State>
        get() = statefulDelegate.state

    override val description: String
        get() = "[$tag] ${state.value.description}"

    fun initialize(
        host: Gate,
        onActivate: () -> Unit,
        onDeactivate: () -> Unit,
        tag: String = host.javaClass.simpleName,
        initialState: Gate.State = Gate.State.Open(),
    ) {
        listenableDelegate.host = host
        this.tag = tag
        onActivationChange = { active -> if (active) onActivate() else onDeactivate() }
        setState(initialState)
    }

    fun start() {
        scope.launch(mainContext) {
            statefulDelegate.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .dropWhile { !it }
                .collect(onActivationChange)
        }
    }

    override fun isActive(): Boolean = statefulDelegate.subscriptionCount.value > 0

    override fun isBlocking(): Boolean = state.value is Gate.State.Closed

    fun setState(state: Gate.State) {
        statefulDelegate.setState(state)
    }

    suspend fun closeFor(duration: Duration, reason: String, openReason: String? = null) {
        mutex.withLock {
            setState(Gate.State.Closed(reason))
            delay(duration)
            setState(Gate.State.Open(openReason))
        }
    }

    override fun toString(): String = description
}
