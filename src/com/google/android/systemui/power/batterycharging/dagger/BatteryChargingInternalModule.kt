/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.dagger

import com.android.systemui.CoreStartable
import com.google.android.systemui.power.batterycharging.domain.startable.BatteryChargingStartable
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

@Module
interface BatteryChargingInternalModule {
    companion object {
        @Provides
        @IntoMap
        @ClassKey(BatteryChargingStartable::class)
        fun provideBatteryChargingStartable(impl: Lazy<BatteryChargingStartable>): CoreStartable =
            impl.get()
    }
}
