/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common.module

import com.android.systemui.util.settings.GlobalSettings

// ??? R8 inlined this class's members into BatteryChargingModule; only the settings holder is left.
class BatteryChargingUtilsImpl(val globalSettings: GlobalSettings)
