/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics

import android.hardware.biometrics.BiometricSourceType
import android.hardware.biometrics.events.AuthenticationAcquiredInfo
import android.hardware.biometrics.events.AuthenticationErrorInfo
import com.android.systemui.biometrics.shared.model.FingerprintSensorType

sealed class DeviceEntryUnlockEvent(
    val stage: DeviceEntryUnlockStage,
    val type: BiometricSourceType?,
) {
    class Started(
        stage: DeviceEntryUnlockStage,
        type: BiometricSourceType?,
        var fpsSensorType: FingerprintSensorType = FingerprintSensorType.UNKNOWN,
    ) : DeviceEntryUnlockEvent(stage, type)

    class Acquired(
        stage: DeviceEntryUnlockStage,
        type: BiometricSourceType?,
        val authInfo: AuthenticationAcquiredInfo,
    ) : DeviceEntryUnlockEvent(stage, type)

    class Succeeded(stage: DeviceEntryUnlockStage, type: BiometricSourceType?) :
        DeviceEntryUnlockEvent(stage, type)

    class Failed(stage: DeviceEntryUnlockStage, type: BiometricSourceType?) :
        DeviceEntryUnlockEvent(stage, type)

    class Stopped(stage: DeviceEntryUnlockStage, type: BiometricSourceType?) :
        DeviceEntryUnlockEvent(stage, type)

    class Error(
        stage: DeviceEntryUnlockStage,
        type: BiometricSourceType?,
        val authInfo: AuthenticationErrorInfo,
    ) : DeviceEntryUnlockEvent(stage, type)

    class ExitKeyguard(
        stage: DeviceEntryUnlockStage,
        type: BiometricSourceType?,
        val info: ExitKeyguardInfo,
        var unlockToLauncher: Boolean = false,
    ) : DeviceEntryUnlockEvent(stage, type)

    class Unlocked(stage: DeviceEntryUnlockStage, type: BiometricSourceType?) :
        DeviceEntryUnlockEvent(stage, type)

    data class ExitKeyguardInfo(
        val playingCannedAnimation: Boolean,
        val isWakeAndUnlockNotFromDream: Boolean,
        val unlockAnimationStartDelay: Long,
        val unlockAnimationDuration: Long,
    )
}
