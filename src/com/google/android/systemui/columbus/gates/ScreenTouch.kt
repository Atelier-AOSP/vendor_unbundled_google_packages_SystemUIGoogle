/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.system.InputChannelCompat.InputEventListener
import com.android.systemui.shared.system.InputChannelCompat.InputEventReceiver
import com.android.systemui.shared.system.InputMonitorCompat
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.android.systemui.utils.coroutines.flow.flatMapLatestConflated
import com.google.android.systemui.columbus.gates.GateModule.Companion.ACTION_UP_DURATION_MS
import com.google.android.systemui.columbus.gates.GateModule.Companion.LONG_PRESS_ADDED_DURATION_MS
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.QUICK_TAP_INPUT_MONITOR
import com.google.android.systemui.columbus.util.ChoreographerWrapperImpl
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Provider
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class ScreenTouch
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @Main private val mainLooper: Looper,
    @DeviceNotInteractiveGate deviceNotInteractive: GateCompat,
    @Named(QUICK_TAP_INPUT_MONITOR) private val inputMonitorProvider: Provider<InputMonitorCompat>,
    @Named(LONG_PRESS_ADDED_DURATION_MS) private val longPressAddedDuration: Long,
    @Named(ACTION_UP_DURATION_MS) private val actionUpDuration: Long,
    private val choreographer: ChoreographerWrapperImpl,
) : Gate by delegate {
    private val mutex = Mutex()
    private val blockingActions = conflatedCallbackFlow {
        val listener = InputEventListener { event ->
            if (event is MotionEvent) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_DOWN,
                    MotionEvent.ACTION_POINTER_UP -> trySend(event.action)
                }
            }
        }
        val inputMonitor = inputMonitorProvider.get()
        var inputReceiver: InputEventReceiver? = null
        try {
            inputReceiver =
                inputMonitor.getInputReceiver(mainLooper, choreographer.getInstance(), listener)
        } catch (e: RuntimeException) {
            inputMonitor.dispose()
            throw e
        }
        awaitClose {
            try {
                inputReceiver?.dispose()
            } finally {
                inputMonitor.dispose()
            }
        }
    }
    private val closeDurations =
        deviceNotInteractive.state
            .flatMapLatestConflated { state ->
                if (state is Gate.State.Open) blockingActions else emptyFlow()
            }
            .map { action ->
                when (action and MotionEvent.ACTION_MASK) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_POINTER_DOWN ->
                        (ViewConfiguration.getLongPressTimeout() + longPressAddedDuration)
                            .milliseconds
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_POINTER_UP -> actionUpDuration.milliseconds
                    else -> error("No valid delay for MotionEvent action: $action")
                }
            }
    private var collectCloseDurationJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectCloseDurationJob == null) {
                    collectCloseDurationJob =
                        delegate.scope.launch(mainContext) {
                            closeDurations.collectLatest { duration ->
                                delegate.closeFor(duration, "Screen touch")
                            }
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectCloseDurationJob?.cancel()
                collectCloseDurationJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
