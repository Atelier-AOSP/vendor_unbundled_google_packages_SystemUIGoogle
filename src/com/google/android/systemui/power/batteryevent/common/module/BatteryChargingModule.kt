/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common.module

import android.net.Uri
import android.provider.Settings
import com.google.android.systemui.power.batteryevent.aidl.BatteryEventType
import com.google.android.systemui.power.batteryevent.common.EventDataType
import com.google.android.systemui.power.batteryevent.common.data.SystemEventData

/** Reports whether Extreme Charging Mode is on. */
class BatteryChargingModule(private val utils: BatteryChargingUtilsImpl) :
    BaseBatteryEventModule() {
    override val moduleType = BatteryEventType.BATTERY_CHARGING

    override val intentActions = emptyList<String>()

    override val eventDataTypes = emptyList<EventDataType>()

    override val contentUris: List<Uri> = listOf(Settings.Global.getUriFor(BODEGA_ENABLED))

    override fun validate(systemEventData: SystemEventData): Boolean {
        lastValidation = utils.globalSettings.getInt(BODEGA_ENABLED, 0) == 1
        return lastValidation
    }

    private companion object {
        const val BODEGA_ENABLED = "bodega_enabled"
    }
}
