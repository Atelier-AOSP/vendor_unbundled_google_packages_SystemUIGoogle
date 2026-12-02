/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.telephony.data.repository.TelephonyRepository
import dagger.Lazy
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SysUISingleton
class TelephonyOffHook
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @Background private val bgContext: CoroutineContext,
    @Application context: Context,
    private val telephonyRepository: Lazy<TelephonyRepository>,
    private val telephonyManager: Lazy<TelephonyManager>,
) : Gate by delegate {
    private val mutex = Mutex()
    private val telephonyState by lazy {
        telephonyRepository.get().callState.onStart {
            emit(withContext(bgContext) { telephonyManager.get().callStateForSubscription })
        }
    }
    private val deviceHasTelephony =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    private var collectInCallJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        if (!deviceHasTelephony) {
            delegate.setState(Gate.State.Open("Device does not have telephony"))
            return
        }
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectInCallJob == null) {
                    collectInCallJob =
                        delegate.scope.launch(mainContext) {
                            telephonyState.collect(::onCallStateChange)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        if (!deviceHasTelephony) return
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectInCallJob?.cancel()
                collectInCallJob = null
            }
        }
    }

    private fun onCallStateChange(callState: Int) {
        delegate.setState(
            when (callState) {
                TelephonyManager.CALL_STATE_RINGING -> Gate.State.Open("Device ringing")
                TelephonyManager.CALL_STATE_OFFHOOK -> Gate.State.Closed("Device in call")
                else -> Gate.State.Open()
            }
        )
    }

    override fun toString(): String = delegate.description
}
