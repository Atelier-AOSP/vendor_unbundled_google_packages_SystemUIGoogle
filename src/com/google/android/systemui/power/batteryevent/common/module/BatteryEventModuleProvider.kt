/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.common.module

import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.settings.GlobalSettings
import javax.inject.Inject

@SysUISingleton
class BatteryEventModuleProvider
@Inject
constructor(context: Context, globalSettings: GlobalSettings) {
    val eventModuleList: List<BaseBatteryEventModule> =
        listOf(
            ChargingLimitEventModule(),
            DwellDefendBatteryModule(),
            DndOnEventModule(),
            DockDefendBatteryModule(),
            ExtremeLowBatteryEventModule(),
            FullChargedEventModule(),
            LowBatteryEventModule(),
            NotChargingEventModule(),
            AirplaneOnEventModule(),
            ScreenOnEventModule(),
            SevereLowBatteryEventModule(),
            TempDefendBatteryModule(),
            RegularChargingEventModule(context),
            SlowChargingEventModule(context),
            FastChargingEventModule(context),
            WiredIncompatibleChargingEventModule(context, WiredIncompatibleChargingUtilImpl()),
            BatteryChargingModule(BatteryChargingUtilsImpl(globalSettings)),
        )
}
