/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.domain.startable

import android.util.Log
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.statusbar.pipeline.battery.data.repository.BatteryRepository
import com.android.systemui.util.settings.GlobalSettings
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor.BatteryChargingTriggerSource
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keeps Extreme Charging Mode in sync with the plug and eligibility state. */
@OptIn(FlowPreview::class)
@SysUISingleton
class BatteryChargingStartable
@Inject
constructor(
    private val interactor: BatteryChargingInteractor,
    private val batteryRepository: BatteryRepository,
    @Background private val bgScope: CoroutineScope,
    private val globalSettings: GlobalSettings,
) : CoreStartable {
    private data class StateSnapshot(
        val isPlugged: Boolean,
        val isFeatureEnabled: Boolean,
        val isEligible: Boolean,
    )

    override fun start() {
        bgScope.launch {
            try {
                // ??? The meaning of the value 2 is not recoverable.
                globalSettings.putInt(BODEGA_TTF_SUPPRESSION_ENABLED, 2)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to write $BODEGA_TTF_SUPPRESSION_ENABLED", e)
            }
            combine(
                    batteryRepository.isPluggedIn.distinctUntilChanged(),
                    interactor.isFeatureEnabled.distinctUntilChanged(),
                    interactor.isEligible.distinctUntilChanged(),
                    ::StateSnapshot,
                )
                .distinctUntilChanged()
                .debounce(STATE_DEBOUNCE_MS)
                .collect { state ->
                    interactor.updateEligibilityGlobalSetting(state.isEligible)
                    handleStateChange(state)
                }
        }
    }

    override fun onBootCompleted() {
        bgScope.launch {
            try {
                if (interactor.isFeatureEnabled.first()) {
                    Log.d(TAG, "onBootCompleted - disabling bodega feature (previously enabled)")
                    interactor.setBodegaEnabled(false, BatteryChargingTriggerSource.BACKGROUND)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reset bodega state on boot completed", e)
            }
        }
    }

    private suspend fun handleStateChange(state: StateSnapshot) {
        if (state.isFeatureEnabled) {
            if (!state.isPlugged) {
                Log.d(TAG, "handleStateChange - device unplugged")
                interactor.handleDeviceUnplugged()
            } else if (!state.isEligible) {
                Log.d(TAG, "handleStateChange - device not eligible")
                interactor.setBodegaEnabled(false, BatteryChargingTriggerSource.BACKGROUND)
            }
        } else if (state.isPlugged) {
            Log.d(TAG, "handleStateChange - device plugged")
            interactor.handleDevicePlugged()
        }
    }

    private companion object {
        const val TAG = "BatteryChargingStartable"
        const val BODEGA_TTF_SUPPRESSION_ENABLED = "bodega_ttf_suppression_enabled"
        const val STATE_DEBOUNCE_MS = 50L
    }
}
