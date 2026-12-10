/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import android.app.AutomaticZenRule
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryFaceAuthInteractor
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.statusbar.policy.domain.interactor.ZenModeInteractor
import com.android.systemui.util.kotlin.combine
import com.android.systemui.util.settings.repository.UserAwareSecureSettingsRepository
import com.android.systemui.utils.coroutines.flow.flatMapLatestConflated
import com.google.android.systemui.dreams.suppression.data.repository.ActivityRecognitionCHRERepository
import com.google.android.systemui.keyguard.shared.model.FaceAuthLowLightDeviceState
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Collects the device state the face HAL needs for low light face authentication. */
@SysUISingleton
class FaceAuthLowLightDeviceStateInteractor
@Inject
constructor(
    private val zenModeInteractor: ZenModeInteractor,
    secureSettings: UserAwareSecureSettingsRepository,
    activityRecognitionRepository: ActivityRecognitionCHRERepository,
    deviceEntryFaceAuthInteractor: DeviceEntryFaceAuthInteractor,
    powerInteractor: PowerInteractor,
) {
    private val isDrivingActivityRecognized: Flow<Boolean> =
        powerInteractor.isAwake
            .flatMapLatestConflated { isAwake ->
                if (isAwake) activityRecognitionRepository.inVehicle else emptyFlow()
            }
            .onStart { emit(false) }

    private val isDriving: Flow<Boolean> =
        combine(isModeTypeActive(AutomaticZenRule.TYPE_DRIVING), isDrivingActivityRecognized) {
            isDrivingModeActive,
            isInVehicle ->
            isDrivingModeActive || isInVehicle
        }

    private val isBedtimeModeActive: Flow<Boolean> = isModeTypeActive(AutomaticZenRule.TYPE_BEDTIME)

    private val inManualDndModeActive: Flow<Boolean> =
        zenModeInteractor.dndMode.map { it?.isActive ?: false }

    // ??? Stock keeps no fields for these two settings; the names are reconstructed.
    private val isColorInversionActive: Flow<Boolean> =
        secureSettings.boolSetting(Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, false)

    private val isNightLightActive: Flow<Boolean> =
        secureSettings.boolSetting(Settings.Secure.NIGHT_DISPLAY_ACTIVATED, false)

    private val isGrayscaleActive: Flow<Boolean> =
        secureSettings
            .boolSetting(Settings.Secure.ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED, false)
            .flatMapLatest { isDaltonizerEnabled ->
                if (isDaltonizerEnabled) {
                    secureSettings
                        .intSetting(
                            Settings.Secure.ACCESSIBILITY_DISPLAY_DALTONIZER,
                            AccessibilityManager.DALTONIZER_DISABLED,
                        )
                        .map { it == AccessibilityManager.DALTONIZER_SIMULATE_MONOCHROMACY }
                } else {
                    flowOf(false)
                }
            }

    private val _deviceState: Flow<FaceAuthLowLightDeviceState> =
        combine(
            isDriving,
            isBedtimeModeActive,
            inManualDndModeActive,
            isColorInversionActive,
            isNightLightActive,
            isGrayscaleActive,
        ) {
            isDriving,
            isBedtimeModeActive,
            isManualDndModeActive,
            isColorInversionActive,
            isNightLightActive,
            isGrayscaleActive ->
            FaceAuthLowLightDeviceState(
                isDriving = isDriving,
                isBedtimeModeActive = isBedtimeModeActive,
                isManualDndModeActive = isManualDndModeActive,
                isColorInversionActive = isColorInversionActive,
                isNightLightActive = isNightLightActive,
                isGrayscaleActive = isGrayscaleActive,
            )
        }

    val deviceState: Flow<FaceAuthLowLightDeviceState> =
        deviceEntryFaceAuthInteractor.isFaceAuthEnabledAndEnrolledFlow
            .flatMapLatest { isFaceAuthEnabledAndEnrolled ->
                if (isFaceAuthEnabledAndEnrolled) _deviceState else emptyFlow()
            }
            .distinctUntilChanged()

    private fun isModeTypeActive(type: Int): Flow<Boolean> =
        zenModeInteractor.modes.map { modes -> modes.any { it.rule.type == type && it.isActive } }
}
