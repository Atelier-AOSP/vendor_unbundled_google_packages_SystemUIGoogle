/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import android.view.accessibility.AccessibilityManager
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.internal.logging.UiEventLogger
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.statusbar.pipeline.battery.data.repository.BatteryRepository
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.power.batterycharging.logging.BatteryChargingUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Shows the lock screen Extreme Charging button while plugged in with a low battery. */
@SysUISingleton
class KeyguardBatteryChargingInteractor
@Inject
constructor(
    @Application private val scope: CoroutineScope,
    batteryRepository: BatteryRepository,
    private val powerInteractor: PowerInteractor,
    batteryChargingInteractor: BatteryChargingInteractor,
    private val uiEventLogger: UiEventLogger,
    private val accessibilityManager: AccessibilityManager,
) {
    private val _isMenuVisible = MutableStateFlow(false)
    val isMenuVisible: StateFlow<Boolean> = _isMenuVisible.asStateFlow()

    private val _shouldEnableCharging = MutableStateFlow(false)
    val shouldEnableCharging: StateFlow<Boolean> = _shouldEnableCharging.asStateFlow()

    private var delayedHideMenuJob: Job? = null

    init {
        combine(
                batteryRepository.isPluggedIn,
                batteryRepository.level,
                batteryChargingInteractor.isActivityAvailable,
                batteryChargingInteractor.isEligible,
                batteryChargingInteractor.isAdaptiveChargingActive,
            ) { isPluggedIn, level, isActivityAvailable, isEligible, isAdaptiveChargingActive ->
                isPluggedIn &&
                    level != null &&
                    level <= MAX_LEVEL &&
                    isActivityAvailable &&
                    isEligible &&
                    !isAdaptiveChargingActive
            }
            .distinctUntilChanged()
            .filter { it }
            .onEach {
                if (powerInteractor.detailedWakefulness.value.isAwake()) {
                    showMenu()
                }
            }
            .launchIn(scope)

        batteryRepository.isPluggedIn
            .distinctUntilChanged()
            .filter { !it }
            .onEach {
                if (_isMenuVisible.value) {
                    hideMenu()
                }
            }
            .launchIn(scope)
    }

    fun hideMenu() {
        cancelAutomaticMenuHiding()
        _isMenuVisible.value = false
    }

    // ??? Name not recoverable: R8 inlined it into KeyguardBatteryChargingSettingsViewBinder.
    fun onMenuClicked() {
        hideMenu()
        _shouldEnableCharging.value = true
    }

    // ??? Name not recoverable: R8 inlined it into KeyguardBatteryChargingSettingsViewBinder.
    fun onChargingEnabled() {
        _shouldEnableCharging.value = false
    }

    private fun showMenu() {
        _isMenuVisible.value = true
        scheduleAutomaticMenuHiding()
        uiEventLogger.log(BatteryChargingUiEvent.BATTERY_CHARGING_LOCKSCREEN_BUTTON_SHOWN)
    }

    private fun scheduleAutomaticMenuHiding() {
        cancelAutomaticMenuHiding()
        delayedHideMenuJob = scope.launch {
            delay(
                accessibilityManager
                    .getRecommendedTimeoutMillis(
                        DEFAULT_POPUP_MENU_TIMEOUT_MS,
                        AccessibilityManager.FLAG_CONTENT_CONTROLS,
                    )
                    .toLong()
            )
            hideMenu()
        }
    }

    private fun cancelAutomaticMenuHiding() {
        delayedHideMenuJob?.cancel()
        delayedHideMenuJob = null
    }

    private companion object {
        const val MAX_LEVEL = 50
        const val DEFAULT_POPUP_MENU_TIMEOUT_MS = 5000
    }
}
