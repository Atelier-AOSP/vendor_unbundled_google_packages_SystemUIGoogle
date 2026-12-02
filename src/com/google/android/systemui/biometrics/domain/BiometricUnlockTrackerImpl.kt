/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import android.hardware.biometrics.BiometricConstants
import android.hardware.biometrics.BiometricFaceConstants
import android.hardware.biometrics.BiometricFingerprintConstants
import android.hardware.biometrics.BiometricSourceType
import android.os.Trace
import android.provider.Settings
import com.android.app.tracing.TraceStateLogger
import com.android.internal.util.LatencyTracker
import com.android.systemui.biometrics.data.repository.FingerprintPropertyRepository
import com.android.systemui.keyguard.KeyguardUnlockAnimationController
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.biometrics.DeviceEntryUnlockEvent
import com.google.android.systemui.biometrics.DeviceEntryUnlockStage

class BiometricUnlockTrackerImpl(
    private val type: BiometricSourceType,
    latencyTracker: LatencyTracker,
    private val stateMachine: DeviceEntryUnlockStateMachine,
    private val fingerprintPropertyRepository: FingerprintPropertyRepository,
    private val keyguardUnlockAnimationController: KeyguardUnlockAnimationController,
    private val secureSettings: SecureSettings,
) : BiometricUnlockTracker {
    // Replaced on every STARTED event; the initial session is never valid.
    private var metricsLoggerSession =
        DeviceEntryUnlockMetricsLogger.newSession(BiometricSourceType.FINGERPRINT)
    private val traceStateLogger =
        TraceStateLogger(
            if (type == BiometricSourceType.FACE) "FaceUnlockStages" else "FpsUnlockStages"
        )
    private val latencyTrackerWrapper =
        LatencyTrackerWrapper(
            latencyTracker,
            if (type == BiometricSourceType.FACE) {
                LatencyTracker.ACTION_KEYGUARD_FACE_UNLOCK_TO_HOME
            } else {
                LatencyTracker.ACTION_KEYGUARD_FPS_UNLOCK_TO_HOME
            },
        )
    private var lastAcquiredTimeStamp = 0L
    private var lastExitKeyguardTimeStamp = 0L
    private var isSupportedLauncherUnderneath = false

    override fun onStarted(event: DeviceEntryUnlockEvent.Started) {
        if (event.type != type) return
        if (!stateMachine.tryTransitTo(DeviceEntryUnlockStage.STARTED)) {
            latencyTrackerWrapper.onActionCancel()
        }
        metricsLoggerSession = DeviceEntryUnlockMetricsLogger.newSession(type)
        lastAcquiredTimeStamp = 0L
        lastExitKeyguardTimeStamp = 0L
        when (type) {
            BiometricSourceType.FACE ->
                if (secureSettings.getInt(Settings.Secure.FACE_UNLOCK_DISMISSES_KEYGUARD, -1) > 0) {
                    metricsLoggerSession.valid = true
                }
            BiometricSourceType.FINGERPRINT -> {
                event.fpsSensorType = fingerprintPropertyRepository.sensorType.value
                metricsLoggerSession.valid = true
            }
            else -> {}
        }
        metricsLoggerSession.log(event, 0L)
        isSupportedLauncherUnderneath =
            keyguardUnlockAnimationController.isSupportedLauncherUnderneath()
    }

    override fun onAcquired(event: DeviceEntryUnlockEvent.Acquired) {
        if (
            !metricsLoggerSession.valid ||
                event.type != type ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.HAL_ACQUISITION)
        ) {
            return
        }
        traceSfpsPerformantAuthEnabled()
        traceStateLogger.log("${event.stage.name}(${event.authInfo.acquiredInfo})")
        val now = System.currentTimeMillis()
        when (event.authInfo.acquiredInfo) {
            BiometricConstants.BIOMETRIC_ACQUIRED_GOOD -> {}
            BiometricFingerprintConstants.FINGERPRINT_ACQUIRED_START,
            BiometricFaceConstants.FACE_ACQUIRED_START -> {
                latencyTrackerWrapper.onActionCancel()
                latencyTrackerWrapper.onActionStart()
                lastAcquiredTimeStamp = now
            }
            else -> {
                metricsLoggerSession.log(event, now - lastAcquiredTimeStamp)
                lastAcquiredTimeStamp = now
            }
        }
    }

    override fun onSucceeded(event: DeviceEntryUnlockEvent.Succeeded) {
        if (
            !metricsLoggerSession.valid ||
                event.type != type ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.HAL_AUTHENTICATED)
        ) {
            return
        }
        val duration = System.currentTimeMillis() - lastAcquiredTimeStamp
        traceStateLogger.log(event.stage.name)
        metricsLoggerSession.log(event, duration)
    }

    override fun onFailed(event: DeviceEntryUnlockEvent.Failed) {
        if (
            !metricsLoggerSession.valid ||
                event.type != type ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.FAILED)
        ) {
            return
        }
        val duration = System.currentTimeMillis() - lastAcquiredTimeStamp
        traceStateLogger.log(event.stage.name)
        metricsLoggerSession.log(event, duration)
    }

    override fun onStopped(event: DeviceEntryUnlockEvent.Stopped) {
        if (
            !metricsLoggerSession.valid ||
                event.type != type ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.STOPPED)
        ) {
            return
        }
        traceStateLogger.log(event.stage.name)
    }

    override fun onError(event: DeviceEntryUnlockEvent.Error) {
        if (!metricsLoggerSession.valid || event.type != type) return
        val canceledErrorCode =
            when (type) {
                BiometricSourceType.FACE -> BiometricFaceConstants.FACE_ERROR_CANCELED
                BiometricSourceType.FINGERPRINT ->
                    BiometricFingerprintConstants.FINGERPRINT_ERROR_CANCELED
                else -> -1
            }
        if (
            event.authInfo.errCode != canceledErrorCode ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.CANCELED)
        ) {
            return
        }
        traceStateLogger.log(event.stage.name)
        cancel()
    }

    override fun onExitKeyguard(event: DeviceEntryUnlockEvent.ExitKeyguard) {
        if (
            !metricsLoggerSession.valid ||
                event.stage != DeviceEntryUnlockStage.EXIT_KEYGUARD ||
                !stateMachine.tryTransitTo(DeviceEntryUnlockStage.EXIT_KEYGUARD)
        ) {
            return
        }
        lastExitKeyguardTimeStamp = System.currentTimeMillis()
        event.unlockToLauncher = isSupportedLauncherUnderneath
        traceStateLogger.log(
            "${event.stage.name}(${metricsLoggerSession.mapUnlockAnimType(event).ordinal})"
        )
        metricsLoggerSession.log(event, 0L)
    }

    override fun onUnlocked(event: DeviceEntryUnlockEvent.Unlocked) {
        if (!metricsLoggerSession.valid || event.stage != DeviceEntryUnlockStage.UNLOCKED) return
        val now = System.currentTimeMillis()
        if (stateMachine.tryTransitTo(DeviceEntryUnlockStage.UNLOCKED)) {
            val duration = now - lastExitKeyguardTimeStamp
            latencyTrackerWrapper.onActionEnd()
            traceStateLogger.log(event.stage.name)
            metricsLoggerSession.log(event, duration)
            metricsLoggerSession.report()
        } else {
            cancel()
        }
    }

    override fun onTraceCompleted() {
        if (stateMachine.current == DeviceEntryUnlockStage.EXIT_KEYGUARD) {
            cancel()
            stateMachine.tryTransitTo(DeviceEntryUnlockStage.UNKNOWN)
        }
    }

    override fun onSettingChanged(key: String) {
        if (key == Settings.Secure.SFPS_PERFORMANT_AUTH_ENABLED) {
            traceSfpsPerformantAuthEnabled()
        }
    }

    private fun traceSfpsPerformantAuthEnabled() {
        Trace.setCounter(
            Settings.Secure.SFPS_PERFORMANT_AUTH_ENABLED,
            secureSettings.getInt(Settings.Secure.SFPS_PERFORMANT_AUTH_ENABLED, -1).toLong(),
        )
    }

    private fun cancel() {
        latencyTrackerWrapper.onActionCancel()
        lastAcquiredTimeStamp = 0L
        lastExitKeyguardTimeStamp = 0L
    }
}
