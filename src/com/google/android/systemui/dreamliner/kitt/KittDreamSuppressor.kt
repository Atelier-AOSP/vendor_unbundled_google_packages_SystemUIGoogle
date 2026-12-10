/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreamliner.kitt

import android.os.PowerManager
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.google.android.systemui.power.batterycharging.data.repository.BatteryChargingRepository
import com.google.android.systemui.power.batterycharging.data.repository.BatteryChargingRepository.Companion.BODEGA_ENABLED
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Suppresses ambient display during a Dreamliner session while Bodega is enabled. */
@SysUISingleton
class KittDreamSuppressor
@Inject
constructor(
    private val powerManager: PowerManager,
    private val batteryChargingRepository: BatteryChargingRepository,
    @Background private val backgroundScope: CoroutineScope,
) {
    private var bodegaJob: Job? = null
    private val suppressionMutex = Mutex()

    fun start() {
        Log.d(TAG, "start")
        bodegaJob?.cancel()
        bodegaJob =
            batteryChargingRepository.isFeatureEnabled
                .onEach { updateDreamSuppression(it) }
                .launchIn(backgroundScope)
    }

    fun stop() {
        Log.d(TAG, "stop")
        bodegaJob?.cancel()
        bodegaJob = null
        backgroundScope.launch { updateDreamSuppression(false) }
    }

    private suspend fun updateDreamSuppression(suppress: Boolean) {
        Log.d(TAG, "updateDreamSuppression($suppress)")
        suppressionMutex.withLock {
            powerManager.suppressAmbientDisplay(
                BODEGA_ENABLED,
                if (suppress) {
                    PowerManager.FLAG_AMBIENT_SUPPRESSION_DREAM
                } else {
                    PowerManager.FLAG_AMBIENT_SUPPRESSION_NONE
                },
            )
        }
    }

    private companion object {
        const val TAG = "KittDreamSuppressor"
    }
}
