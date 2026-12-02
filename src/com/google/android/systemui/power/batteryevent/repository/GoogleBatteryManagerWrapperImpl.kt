/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.repository

import android.os.IBinder
import com.google.android.systemui.googlebattery.GoogleBatteryManager
import vendor.google.google_battery.IGoogleBattery

class GoogleBatteryManagerWrapperImpl {
    fun initHalInterface(deathRecipient: IBinder.DeathRecipient?): IGoogleBattery? =
        deathRecipient?.let { GoogleBatteryManager.initHalInterface(it) }

    fun destroyHalInterface(
        googleBattery: IGoogleBattery?,
        deathRecipient: IBinder.DeathRecipient?,
    ) {
        GoogleBatteryManager.destroyHalInterface(googleBattery, deathRecipient)
    }
}
