/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common

import android.net.Uri
import com.google.android.systemui.power.batteryevent.aidl.BatteryEventType

data class BatteryEventSubscriber(
    val batteryEventType: BatteryEventType,
    val actions: List<String>,
    val eventDataType: List<EventDataType>,
    val contentUris: List<Uri>,
)
