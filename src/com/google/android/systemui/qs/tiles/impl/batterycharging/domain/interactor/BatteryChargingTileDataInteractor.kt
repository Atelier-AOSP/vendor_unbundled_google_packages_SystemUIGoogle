/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor

import android.os.UserHandle
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileDataInteractor
import com.android.systemui.qs.tiles.base.domain.model.DataUpdateTrigger
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model.BatteryChargingTileModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@SysUISingleton
class BatteryChargingTileDataInteractor
@Inject
constructor(val interactor: BatteryChargingInteractor) :
    QSTileDataInteractor<BatteryChargingTileModel> {

    override fun tileData(
        user: UserHandle,
        triggers: Flow<DataUpdateTrigger>,
    ): Flow<BatteryChargingTileModel> =
        combine(
            interactor.isFeatureEnabled,
            interactor.isEligible,
            interactor.isActivityAvailable,
            ::BatteryChargingTileModel,
        )

    override fun availability(user: UserHandle): Flow<Boolean> = interactor.isTileAvailable
}
