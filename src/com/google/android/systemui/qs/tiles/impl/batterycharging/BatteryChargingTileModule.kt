/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.batterycharging

import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.pipeline.domain.model.AutoAddable
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.shared.model.TileCategory
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileAvailabilityInteractor
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileUIConfig
import com.android.systemui.qs.tiles.base.ui.viewmodel.QSTileViewModel
import com.android.systemui.qs.tiles.base.ui.viewmodel.QSTileViewModelFactory
import com.google.android.systemui.qs.pipeline.domain.autoaddable.BatteryChargingAutoAddable
import com.google.android.systemui.qs.tiles.BatteryChargingTile
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor.BatteryChargingTileDataInteractor
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor.BatteryChargingTileUserActionInteractor
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model.BatteryChargingTileModel
import com.google.android.systemui.qs.tiles.impl.batterycharging.ui.mapper.BatteryChargingTileMapper
import com.google.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet
import dagger.multibindings.StringKey

// No stock name survives for this module.
@Module
interface BatteryChargingTileModule {

    @Binds
    @IntoMap
    @StringKey(BatteryChargingTile.TILE_SPEC)
    fun bindBatteryChargingTile(tile: BatteryChargingTile): QSTileImpl<*>

    @Binds
    @IntoMap
    @StringKey(BatteryChargingTile.TILE_SPEC)
    fun bindBatteryChargingTileAvailabilityInteractor(
        impl: BatteryChargingTileDataInteractor
    ): QSTileAvailabilityInteractor

    @Binds
    @IntoSet
    fun bindBatteryChargingAutoAddable(impl: BatteryChargingAutoAddable): AutoAddable

    companion object {
        @Provides
        @IntoMap
        @StringKey(BatteryChargingTile.TILE_SPEC)
        fun provideBatteryChargingTileConfig(uiEventLogger: QsEventLogger): QSTileConfig =
            QSTileConfig(
                tileSpec = TileSpec.create(BatteryChargingTile.TILE_SPEC),
                uiConfig =
                    QSTileUIConfig.Resource(
                        iconRes = R.drawable.qs_battery_charging_icon,
                        labelRes = R.string.qs_battery_charging_tile_label,
                    ),
                instanceId = uiEventLogger.getNewInstanceId(),
                category = TileCategory.UTILITIES,
            )

        @Provides
        @IntoMap
        @StringKey(BatteryChargingTile.TILE_SPEC)
        fun provideBatteryChargingTileViewModel(
            factory: QSTileViewModelFactory.Static<BatteryChargingTileModel>,
            mapper: BatteryChargingTileMapper,
            stateInteractor: BatteryChargingTileDataInteractor,
            userActionInteractor: BatteryChargingTileUserActionInteractor,
        ): QSTileViewModel =
            factory.create(
                TileSpec.create(BatteryChargingTile.TILE_SPEC),
                userActionInteractor,
                stateInteractor,
                mapper,
            )
    }
}
