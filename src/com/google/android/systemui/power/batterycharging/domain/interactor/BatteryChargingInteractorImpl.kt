/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.domain.interactor

import android.os.BatteryManager
import android.util.Log
import com.android.internal.logging.UiEventLogger
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.time.SystemClock
import com.google.android.systemui.power.batterycharging.data.repository.BatteryChargingRepository
import com.google.android.systemui.power.batterycharging.data.repository.BatteryChargingRepository.BatteryState
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor.BatteryChargingTriggerSource
import com.google.android.systemui.power.batterycharging.logging.BatteryChargingUiEvent
import com.google.android.systemui.power.batterycharging.ui.dialog.BatteryChargingIntroController
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SysUISingleton
class BatteryChargingInteractorImpl
@Inject
constructor(
    private val repository: BatteryChargingRepository,
    private val systemClock: SystemClock,
    private val batteryChargingIntroController: BatteryChargingIntroController,
    private val uiEventLogger: UiEventLogger,
) : BatteryChargingInteractor {
    private val mutex = Mutex()

    override val isEligible: Flow<Boolean> =
        combine(
                repository.batteryState,
                repository.isChargeLimitSettingEnabled,
                repository.isFeatureEnabled,
                ::checkBasicEligibility,
            )
            .flatMapLatest { isBasicEligible ->
                if (isBasicEligible) flow { emit(checkHalEligibility()) } else flowOf(false)
            }
            .distinctUntilChanged()

    override val isFeatureEnabled: Flow<Boolean> = repository.isFeatureEnabled

    override val isActivityAvailable: StateFlow<Boolean> = repository.isActivityAvailable

    override val isAdaptiveChargingActive: Flow<Boolean> = repository.isAdaptiveChargingActive

    // ??? Stock maps the value through unchanged; a second condition was likely folded away.
    override val isTileAvailable: Flow<Boolean> =
        isActivityAvailable.map { it }.distinctUntilChanged()

    override suspend fun checkEligibility(): Boolean {
        val batteryState = repository.getBatteryStateSnapshot()
        val isChargeLimitEnabled = repository.getChargeLimitEnabledSnapshot()
        val isFeatureEnabled = repository.isFeatureEnabled.first()
        if (!checkBasicEligibility(batteryState, isChargeLimitEnabled, isFeatureEnabled)) {
            return false
        }
        return checkHalEligibility()
    }

    override suspend fun handleDevicePlugged() {
        if (repository.isFeatureEnabled.first()) {
            return
        }
        if (!repository.prefs.getBoolean(BatteryChargingRepository.KEY_WAS_ENABLED, false)) {
            return
        }
        // ??? Stock also carries a re-enable branch for a replug within a window after the
        // unplug ("Re-enabling: replugged within window and eligible." / "Not re-enabling: within
        // window but no longer eligible."), but the window check was folded to false, so only
        // this path remains.
        repository.prefs.getLong(BatteryChargingRepository.KEY_LAST_UNPLUG_TIMESTAMP_MS, 0L)
        Log.d(TAG, "Not re-enabling: not within window.")
        repository.setWasEnabledBeforeUnplug(false)
    }

    override suspend fun handleDeviceUnplugged() {
        val isEnabled = repository.isFeatureEnabled.first()
        repository.setWasEnabledBeforeUnplug(isEnabled)
        repository.prefs
            .edit()
            .putLong(
                BatteryChargingRepository.KEY_LAST_UNPLUG_TIMESTAMP_MS,
                systemClock.currentTimeMillis(),
            )
            .apply()
        if (isEnabled) {
            Log.d(TAG, "Disabling bodega because device is unplugged.")
            setBodegaEnabled(false, BatteryChargingTriggerSource.BACKGROUND)
        }
    }

    override suspend fun setBodegaEnabled(enabled: Boolean, source: BatteryChargingTriggerSource) {
        try {
            var changed = false
            mutex.withLock {
                if (repository.isFeatureEnabled.first() == enabled) {
                    return@withLock
                }
                val introScreenShown =
                    repository.prefs.getBoolean(
                        BatteryChargingRepository.KEY_INTRO_SCREEN_SHOWN,
                        false,
                    )
                if (
                    enabled && !introScreenShown && source != BatteryChargingTriggerSource.SETTINGS
                ) {
                    if (batteryChargingIntroController.showIntroScreen()) {
                        repository.setBodegaEnabled(true)
                        changed = true
                    }
                    setIntroScreenShown()
                } else {
                    repository.setBodegaEnabled(enabled)
                    changed = true
                    if (enabled && source == BatteryChargingTriggerSource.SETTINGS) {
                        setIntroScreenShown()
                    }
                }
            }
            if (changed) {
                uiEventLogger.log(getUiEvent(source, enabled))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Failed to set bodega enabled state.", e)
        }
    }

    override suspend fun updateEligibilityGlobalSetting(isEligible: Boolean) {
        repository.updateEligibilityGlobalSetting(isEligible)
    }

    private suspend fun checkHalEligibility(): Boolean {
        val isHardwareAllow = (repository.getBodegaInfo()?.deltaSoc ?: -1) >= 0
        Log.d(TAG, "isHardwareAllow = $isHardwareAllow")
        return isHardwareAllow
    }

    private fun setIntroScreenShown() {
        repository.prefs
            .edit()
            .putBoolean(BatteryChargingRepository.KEY_INTRO_SCREEN_SHOWN, true)
            .apply()
    }

    private fun getUiEvent(source: BatteryChargingTriggerSource, enabled: Boolean) =
        when (source) {
            BatteryChargingTriggerSource.QS_TILE ->
                if (enabled) {
                    BatteryChargingUiEvent.BATTERY_CHARGING_ENABLED_QS_TILE
                } else {
                    BatteryChargingUiEvent.BATTERY_CHARGING_DISABLED_QS_TILE
                }
            BatteryChargingTriggerSource.SETTINGS ->
                if (enabled) {
                    BatteryChargingUiEvent.BATTERY_CHARGING_ENABLED_SETTINGS
                } else {
                    BatteryChargingUiEvent.BATTERY_CHARGING_DISABLED_SETTINGS
                }
            BatteryChargingTriggerSource.LOCKSCREEN ->
                if (enabled) {
                    BatteryChargingUiEvent.BATTERY_CHARGING_ENABLED_LOCKSCREEN
                } else {
                    BatteryChargingUiEvent.BATTERY_CHARGING_DISABLED_LOCKSCREEN
                }
            BatteryChargingTriggerSource.BACKGROUND ->
                if (enabled) {
                    BatteryChargingUiEvent.BATTERY_CHARGING_ENABLED_BACKGROUND
                } else {
                    BatteryChargingUiEvent.BATTERY_CHARGING_DISABLED_BACKGROUND
                }
        }

    private companion object {
        const val TAG = "BatteryChargingInteractorImpl"
        const val MAX_LEVEL_TO_ENABLE = 50
        const val CHARGE_LIMIT_LEVEL = 80
        const val FULL_LEVEL = 100

        fun checkBasicEligibility(
            batteryState: BatteryState,
            isChargeLimitEnabled: Boolean,
            isFeatureEnabled: Boolean,
        ): Boolean {
            val level = batteryState.level
            Log.d(
                TAG,
                "plug = ${batteryState.plugged}, level = $level, status = ${batteryState.status}" +
                    ", chargingStatus = ${batteryState.chargingStatus}" +
                    ", isFeatureEnabled = $isFeatureEnabled",
            )
            if (!batteryState.plugged) {
                Log.d(TAG, "Device unplugged!")
                return false
            }
            if (!isFeatureEnabled && level > MAX_LEVEL_TO_ENABLE) {
                Log.d(TAG, "Battery level > 50% and not enabled, level = $level")
                return false
            }
            if (batteryState.status == BatteryManager.BATTERY_STATUS_FULL || level >= FULL_LEVEL) {
                Log.d(TAG, "Device fully charged!")
                return false
            }
            if (
                batteryState.chargingStatus == BatteryManager.CHARGING_POLICY_ADAPTIVE_LONGLIFE &&
                    isChargeLimitEnabled &&
                    level >= CHARGE_LIMIT_LEVEL
            ) {
                Log.d(TAG, "Reached charge limit!")
                return false
            }
            return true
        }
    }
}
