/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.repository

import android.os.Bundle

interface BatteryTimePredictionRepository {
    suspend fun getTimeToTargetSocPredictions(targetSocs: IntArray): Bundle
}
