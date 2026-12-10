/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.repository

import android.os.Bundle
import android.os.IBinder
import android.util.Log
import com.android.systemui.dagger.qualifiers.Background
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import vendor.google.google_battery.IGoogleBattery

class BatteryTimePredictionRepositoryImpl
@Inject
constructor(
    private val googleBatteryManagerWrapper: GoogleBatteryManagerWrapperImpl,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : BatteryTimePredictionRepository {
    private val deathRecipient = IBinder.DeathRecipient { Log.e(TAG, "Service died!!") }

    override suspend fun getTimeToTargetSocPredictions(targetSocs: IntArray): Bundle =
        withContext(backgroundDispatcher) {
            val googleBattery = googleBatteryManagerWrapper.initHalInterface(deathRecipient)
            if (googleBattery == null) {
                Log.w(TAG, "IGoogleBattery service not available")
                return@withContext Bundle()
            }
            try {
                buildPredictions(googleBattery, targetSocs)
            } finally {
                runCatching {
                        googleBatteryManagerWrapper.destroyHalInterface(
                            googleBattery,
                            deathRecipient,
                        )
                    }
                    .onFailure { Log.e(TAG, "Failed to destroy HAL interface", it) }
            }
        }

    private fun buildPredictions(googleBattery: IGoogleBattery, targetSocs: IntArray): Bundle {
        val predictions = Bundle(targetSocs.size)
        for (targetSoc in targetSocs) {
            val key = "time_to_target_${targetSoc}_seconds"
            val timeToSoc =
                runCatching { googleBattery.getTimeToTargetSoc(targetSoc) }
                    .getOrElse {
                        Log.e(TAG, "Failed to call getTimeToTargetSoc for $targetSoc", it)
                        -1
                    }
            if (timeToSoc < 0) {
                Log.i(TAG, "timeToSoc is unavailable for targetSoc=$targetSoc")
            }
            predictions.putInt(key, timeToSoc.takeIf { it >= 0 } ?: -1)
        }
        return predictions
    }

    private companion object {
        const val TAG = "BatteryTimePredictionRepositoryImpl"
    }
}
