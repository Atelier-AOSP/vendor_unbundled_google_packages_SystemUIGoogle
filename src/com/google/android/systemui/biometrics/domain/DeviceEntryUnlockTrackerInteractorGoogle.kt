/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.systemui.biometrics.data.repository.FingerprintPropertyRepository
import com.android.systemui.biometrics.shared.model.FingerprintSensorType
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.google.android.systemui.biometrics.DeviceEntryUnlockEvent
import com.google.android.systemui.biometrics.DeviceEntryUnlockStage
import com.google.android.systemui.biometrics.repository.DeviceEntryUnlockTrackerRepositoryGoogle
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Feeds device entry unlock events to the per-modality [BiometricUnlockTracker]s. */
@SysUISingleton
class DeviceEntryUnlockTrackerInteractorGoogle
@Inject
constructor(
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    private val keyguardManager: KeyguardManager,
    private val keyguardUpdateManager: KeyguardUpdateMonitor,
    private val biometricManager: BiometricManager?,
    repository: DeviceEntryUnlockTrackerRepositoryGoogle,
    private val fingerprintPropertyRepository: FingerprintPropertyRepository,
    private val trackers: Set<@JvmSuppressWildcards BiometricUnlockTracker>,
) {
    private val unlockEvent = repository.deviceEntryUnlockEvent
    private val sfpsUnlockAnytimeSettings = repository.sfpsUnlockAnytimeEnabled

    init {
        CoroutineScope(backgroundDispatcher).launch { traceSfpsUnlockAnytimeSettings() }
    }

    suspend fun traceDeviceEntryUnlock() {
        withContext(backgroundDispatcher) {
            val isDeviceSecure = keyguardManager.isDeviceSecure
            val isUnlockingWithBiometricAllowed =
                keyguardUpdateManager.isUnlockingWithBiometricAllowed(
                    /* isStrongBiometric= */ false
                )
            val canAuthenticate =
                biometricManager?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                    BiometricManager.BIOMETRIC_SUCCESS
            if (isDeviceSecure && isUnlockingWithBiometricAllowed && canAuthenticate) {
                traceDeviceEntryUnlockInternal()
            }
        }
    }

    private suspend fun traceDeviceEntryUnlockInternal() {
        // ??? onStart and onEach are empty in stock: R8 strips Log.v calls
        // (-maximumremovedandroidloglevel 2), so what they logged is not recoverable.
        unlockEvent
            .onStart {}
            .onCompletion { trackers.forEach { it.onTraceCompleted() } }
            .onEach {}
            .collect { event ->
                when (event.stage) {
                    DeviceEntryUnlockStage.CANCELED ->
                        trackers.forEach { it.onError(event as DeviceEntryUnlockEvent.Error) }
                    DeviceEntryUnlockStage.HAL_ACQUISITION ->
                        trackers.forEach { it.onAcquired(event as DeviceEntryUnlockEvent.Acquired) }
                    DeviceEntryUnlockStage.HAL_AUTHENTICATED ->
                        trackers.forEach {
                            it.onSucceeded(event as DeviceEntryUnlockEvent.Succeeded)
                        }
                    DeviceEntryUnlockStage.EXIT_KEYGUARD ->
                        trackers.forEach {
                            it.onExitKeyguard(event as DeviceEntryUnlockEvent.ExitKeyguard)
                        }
                    DeviceEntryUnlockStage.STARTED ->
                        trackers.forEach { it.onStarted(event as DeviceEntryUnlockEvent.Started) }
                    DeviceEntryUnlockStage.STOPPED ->
                        trackers.forEach { it.onStopped(event as DeviceEntryUnlockEvent.Stopped) }
                    DeviceEntryUnlockStage.UNKNOWN -> {}
                    DeviceEntryUnlockStage.UNLOCKED ->
                        trackers.forEach { it.onUnlocked(event as DeviceEntryUnlockEvent.Unlocked) }
                    DeviceEntryUnlockStage.FAILED ->
                        trackers.forEach { it.onFailed(event as DeviceEntryUnlockEvent.Failed) }
                }
            }
    }

    private suspend fun traceSfpsUnlockAnytimeSettings() {
        if (fingerprintPropertyRepository.sensorType.value != FingerprintSensorType.POWER_BUTTON) {
            return
        }
        withContext(backgroundDispatcher) {
            sfpsUnlockAnytimeSettings.collect { key ->
                trackers.forEach { it.onSettingChanged(key) }
            }
        }
    }
}
