/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository

import android.os.PowerManager
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.stateIn

@SysUISingleton
class AodSuppressionThermalStatusRepositoryImpl
@Inject
constructor(
    private val powerManager: PowerManager,
    @Background private val bgExecutor: Executor,
    @Background bgScope: CoroutineScope,
) {
    val thermalStatus: StateFlow<Int?> =
        callbackFlow {
                val listener =
                    object : PowerManager.OnThermalStatusChangedListener {
                        override fun onThermalStatusChanged(status: Int) {
                            Log.d(TAG, "onThermalStatusChanged: status=$status")
                            trySend(status)
                        }
                    }
                powerManager.addThermalStatusListener(bgExecutor, listener)
                awaitClose { powerManager.removeThermalStatusListener(listener) }
            }
            .stateIn(bgScope, SharingStarted.WhileSubscribed(5000), null)

    private companion object {
        const val TAG = "AodSuppressionThermal"
    }
}
