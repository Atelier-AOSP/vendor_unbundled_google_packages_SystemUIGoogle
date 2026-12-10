/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common.module

import android.net.Uri
import com.google.android.systemui.power.batteryevent.aidl.BatteryEventType
import com.google.android.systemui.power.batteryevent.common.EventDataType
import com.google.android.systemui.power.batteryevent.common.data.SystemEventData

abstract class BaseBatteryEventModule {
    var lastValidation: Boolean = false

    abstract val moduleType: BatteryEventType

    abstract val intentActions: List<String>

    abstract val eventDataTypes: List<EventDataType>
    open val contentUris: List<Uri> = emptyList()

    abstract fun validate(systemEventData: SystemEventData): Boolean
}
