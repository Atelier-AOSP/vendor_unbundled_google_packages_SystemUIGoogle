/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor

import android.content.Intent
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.qs.tiles.base.domain.actions.QSTileIntentUserInputHandler
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileUserActionInteractor
import com.android.systemui.qs.tiles.base.domain.model.QSTileInput
import com.android.systemui.qs.tiles.base.shared.model.QSTileUserAction
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor.BatteryChargingTriggerSource
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model.BatteryChargingTileModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first

@SysUISingleton
class BatteryChargingTileUserActionInteractor
@Inject
constructor(
    private val interactor: BatteryChargingInteractor,
    private val qsTileIntentUserActionHandler: QSTileIntentUserInputHandler,
) : QSTileUserActionInteractor<BatteryChargingTileModel> {

    override suspend fun handleInput(input: QSTileInput<BatteryChargingTileModel>) {
        when (val action = input.action) {
            is QSTileUserAction.Click -> {
                if (input.data.isEligible) {
                    handleClick(!input.data.isEnabled)
                }
            }
            is QSTileUserAction.LongClick -> {
                Log.d(TAG, "handleLongClick: launching activity.")
                qsTileIntentUserActionHandler.handle(action.expandable, BATTERY_CHARGING_INTENT)
            }
            is QSTileUserAction.ToggleClick -> {}
        }
    }

    /** Sets the mode to [enabled], or toggles it when [enabled] is null. */
    suspend fun handleClick(enabled: Boolean?) {
        interactor.setBodegaEnabled(
            enabled ?: !interactor.isFeatureEnabled.first(),
            BatteryChargingTriggerSource.QS_TILE,
        )
    }

    companion object {
        private const val TAG = "BatteryChargingTileUserActionInteractor"

        val BATTERY_CHARGING_INTENT: Intent
            get() =
                Intent("com.google.android.settings.intelligence.action.BATTERY_CHARGING")
                    .setPackage("com.google.android.settings.intelligence")
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
