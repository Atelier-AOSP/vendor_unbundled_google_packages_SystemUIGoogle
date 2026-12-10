/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model

data class BatteryChargingTileModel(
    val isEnabled: Boolean,
    val isEligible: Boolean,
    val isActivityAvailable: Boolean,
)
