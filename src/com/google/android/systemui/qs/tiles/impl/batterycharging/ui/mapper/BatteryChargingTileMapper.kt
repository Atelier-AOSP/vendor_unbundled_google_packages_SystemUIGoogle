/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.batterycharging.ui.mapper

import android.content.res.Resources
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileState
import com.android.systemui.qs.tiles.base.ui.model.QSTileDataToStateMapper
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model.BatteryChargingTileModel
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Maps [BatteryChargingTileModel] to [QSTileState]. */
@SysUISingleton
class BatteryChargingTileMapper
@Inject
constructor(@Main private val resources: Resources, private val theme: Resources.Theme) :
    QSTileDataToStateMapper<BatteryChargingTileModel> {

    override fun map(config: QSTileConfig, data: BatteryChargingTileModel): QSTileState =
        QSTileState.build(resources, theme, config.uiConfig) {
            icon =
                Icon.Loaded(
                    resources.getDrawable(R.drawable.qs_battery_charging_icon, theme),
                    contentDescription = null,
                    resId = R.drawable.qs_battery_charging_icon,
                )
            contentDescription = label
            supportedActions =
                setOfNotNull(
                    QSTileState.UserAction.CLICK,
                    if (data.isActivityAvailable) QSTileState.UserAction.LONG_CLICK else null,
                )
            if (!data.isEligible || !data.isActivityAvailable) {
                activationState = QSTileState.ActivationState.UNAVAILABLE
                secondaryLabel =
                    resources.getString(R.string.qs_battery_charging_tile_state_unavailable)
            } else if (data.isEnabled) {
                activationState = QSTileState.ActivationState.ACTIVE
            } else {
                activationState = QSTileState.ActivationState.INACTIVE
            }
        }
}
