/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.logging

import com.android.internal.logging.UiEvent
import com.android.internal.logging.UiEventLogger

enum class BatteryChargingUiEvent(private val id: Int) : UiEventLogger.UiEventEnum {
    @UiEvent(doc = "Extreme Charging Mode turned on from Settings")
    BATTERY_CHARGING_ENABLED_SETTINGS(2685),
    @UiEvent(doc = "Extreme Charging Mode turned off from Settings")
    BATTERY_CHARGING_DISABLED_SETTINGS(2686),
    @UiEvent(doc = "Extreme Charging Mode turned on from the Quick Settings tile")
    BATTERY_CHARGING_ENABLED_QS_TILE(2687),
    @UiEvent(doc = "Extreme Charging Mode turned off from the Quick Settings tile")
    BATTERY_CHARGING_DISABLED_QS_TILE(2688),
    @UiEvent(doc = "Extreme Charging Mode turned on from the lock screen")
    BATTERY_CHARGING_ENABLED_LOCKSCREEN(2689),
    @UiEvent(doc = "Extreme Charging Mode turned off from the lock screen")
    BATTERY_CHARGING_DISABLED_LOCKSCREEN(2690),
    @UiEvent(doc = "Extreme Charging Mode turned on automatically")
    BATTERY_CHARGING_ENABLED_BACKGROUND(2691),
    @UiEvent(doc = "Extreme Charging Mode turned off automatically")
    BATTERY_CHARGING_DISABLED_BACKGROUND(2692),
    @UiEvent(doc = "Extreme Charging Mode lock screen button shown")
    BATTERY_CHARGING_LOCKSCREEN_BUTTON_SHOWN(2700);

    override fun getId() = id
}
