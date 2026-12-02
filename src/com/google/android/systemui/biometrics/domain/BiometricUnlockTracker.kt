/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import com.google.android.systemui.biometrics.DeviceEntryUnlockEvent

/**
 * Tracks the device entry unlock stages of one biometric modality.
 *
 * Stock R8 merged this interface into its only implementation and inlined the calls into
 * [DeviceEntryUnlockTrackerInteractorGoogle]; the type name comes from the generated component's
 * setOfBiometricUnlockTracker(). The method names are reconstructed.
 */
interface BiometricUnlockTracker {
    fun onStarted(event: DeviceEntryUnlockEvent.Started)

    fun onAcquired(event: DeviceEntryUnlockEvent.Acquired)

    fun onSucceeded(event: DeviceEntryUnlockEvent.Succeeded)

    fun onFailed(event: DeviceEntryUnlockEvent.Failed)

    fun onStopped(event: DeviceEntryUnlockEvent.Stopped)

    fun onError(event: DeviceEntryUnlockEvent.Error)

    fun onExitKeyguard(event: DeviceEntryUnlockEvent.ExitKeyguard)

    fun onUnlocked(event: DeviceEntryUnlockEvent.Unlocked)

    /** Called when the unlock event flow completes, e.g. when the keyguard view stops. */
    fun onTraceCompleted()

    fun onSettingChanged(key: String)
}
