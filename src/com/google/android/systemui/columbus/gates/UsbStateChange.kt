/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.content.IntentFilter
import android.hardware.usb.UsbManager
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.TRANSIENT_GATE_DURATION
import javax.inject.Inject
import javax.inject.Named
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class UsbStateChange
@Inject
constructor(
    @Named(TRANSIENT_GATE_DURATION) private val gateDuration: Long,
    broadcastDispatcher: BroadcastDispatcher,
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
) : Gate by delegate {
    private val mutex = Mutex()
    private val usbStateChanges =
        broadcastDispatcher.broadcastFlow(IntentFilter(UsbManager.ACTION_USB_STATE))
    private var collectUsbStateJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectUsbStateJob == null) {
                    collectUsbStateJob =
                        delegate.scope.launch(mainContext) {
                            usbStateChanges.collectLatest {
                                delegate.closeFor(gateDuration.milliseconds, "USB state changed")
                            }
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectUsbStateJob?.cancel()
                collectUsbStateJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
