/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common.data

import android.content.Intent
import android.os.BatteryManager

data class BatteryExtras(
    val plugged: Int,
    val scale: Int,
    val level: Int,
    val chargingStatus: Int,
    val maxChargingCurrent: Int,
    val maxChargingVoltage: Int,
    val status: Int,
) {
    constructor(
        intent: Intent
    ) : this(
        plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
        scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100),
        level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0),
        chargingStatus =
            intent.getIntExtra(
                BatteryManager.EXTRA_CHARGING_STATUS,
                BatteryManager.CHARGING_POLICY_DEFAULT,
            ),
        maxChargingCurrent = intent.getIntExtra(BatteryManager.EXTRA_MAX_CHARGING_CURRENT, 0),
        maxChargingVoltage = intent.getIntExtra(BatteryManager.EXTRA_MAX_CHARGING_VOLTAGE, 0),
        status =
            intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
    )
}
