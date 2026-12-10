/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.pipeline.domain.autoaddable

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.qs.pipeline.domain.model.AutoAddSignal
import com.android.systemui.qs.pipeline.domain.model.AutoAddTracking
import com.android.systemui.qs.pipeline.domain.model.AutoAddable
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.qs.tiles.BatteryChargingTile
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** Adds the Extreme Charging tile the first time the mode is turned on. */
@SysUISingleton
class BatteryChargingAutoAddable
@Inject
constructor(private val interactor: BatteryChargingInteractor) : AutoAddable {

    private val spec = TileSpec.create(BatteryChargingTile.TILE_SPEC)

    override fun autoAddSignal(userId: Int): Flow<AutoAddSignal> =
        interactor.isFeatureEnabled.filter { it }.map { AutoAddSignal.Add(spec) }

    override val autoAddTracking: AutoAddTracking
        get() = AutoAddTracking.IfNotAdded(spec)

    override val description = "BatteryChargingAutoAddable ($autoAddTracking)"
}
