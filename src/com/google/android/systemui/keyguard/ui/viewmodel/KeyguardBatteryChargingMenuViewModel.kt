/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.viewmodel

import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.shared.model.Text
import com.android.systemui.common.ui.domain.interactor.ConfigurationInteractor
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.keyguard.domain.interactor.KeyguardBatteryChargingInteractor
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** View model of the lock screen Extreme Charging popup button. */
class KeyguardBatteryChargingMenuViewModel
@Inject
constructor(
    private val interactor: KeyguardBatteryChargingInteractor,
    @Main configurationInteractor: ConfigurationInteractor,
) {
    val isVisible: Flow<Boolean> = interactor.isMenuVisible

    val shouldEnableCharging: StateFlow<Boolean> = interactor.shouldEnableCharging

    val icon: Icon = Icon.Resource(R.drawable.qs_battery_charging_icon, contentDescription = null)

    val text: Text = Text.Resource(R.string.battery_charging_label)

    val textSize: Flow<Int> =
        configurationInteractor.dimensionPixelSize(
            com.android.internal.R.dimen.text_size_small_material
        )

    fun onMenuClicked() {
        interactor.onMenuClicked()
    }

    fun onChargingEnabled() {
        interactor.onChargingEnabled()
    }
}
