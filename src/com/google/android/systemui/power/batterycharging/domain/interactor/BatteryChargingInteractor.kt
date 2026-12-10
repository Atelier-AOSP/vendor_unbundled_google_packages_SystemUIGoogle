/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.domain.interactor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Extreme Charging Mode ("bodega"): pauses background activity for a faster charge. */
// R8 devirtualized every call onto BatteryChargingInteractorImpl and stripped the members; they
// are declared here with the implementation's names.
interface BatteryChargingInteractor {
    val isFeatureEnabled: Flow<Boolean>
    val isEligible: Flow<Boolean>
    val isActivityAvailable: StateFlow<Boolean>
    val isAdaptiveChargingActive: Flow<Boolean>
    val isTileAvailable: Flow<Boolean>

    suspend fun setBodegaEnabled(enabled: Boolean, source: BatteryChargingTriggerSource)

    suspend fun checkEligibility(): Boolean

    suspend fun handleDevicePlugged()

    suspend fun handleDeviceUnplugged()

    // ??? Inlined into BatteryChargingStartable; named after the repository method it calls.
    suspend fun updateEligibilityGlobalSetting(isEligible: Boolean)

    enum class BatteryChargingTriggerSource {
        QS_TILE,
        SETTINGS,
        LOCKSCREEN,
        BACKGROUND,
    }
}
