/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import android.frameworks.stats.IStats
import android.frameworks.stats.VendorAtom
import android.frameworks.stats.VendorAtomValue
import android.hardware.biometrics.BiometricSourceType
import android.hardware.biometrics.BiometricsProtoEnums
import android.hardware.google.pixel.vendor.PixelAtoms.BiometricDeviceEntryUnlockLatencyReported.FpsSensorType
import android.hardware.google.pixel.vendor.PixelAtoms.BiometricDeviceEntryUnlockLatencyReported.UnlockAnimType
import android.os.ServiceManager
import android.util.Log
import com.android.systemui.biometrics.shared.model.FingerprintSensorType
import com.google.android.systemui.biometrics.DeviceEntryUnlockEvent
import com.google.android.systemui.biometrics.DeviceEntryUnlockStage

private const val TAG = "DEUMetricsLogger"

// ??? Vendor PixelAtoms field number of BiometricDeviceEntryUnlockLatencyReported; stock inlines
// the value and the vendor Atom message is not available.
private const val BIOMETRIC_DEVICE_ENTRY_UNLOCK_LATENCY_REPORTED = 100246

private val ISTATS_INSTANCE_NAME = "${IStats.DESCRIPTOR}/default"

/** Reports BiometricDeviceEntryUnlockLatencyReported vendor atoms to IStats. */
object DeviceEntryUnlockMetricsLogger {
    private val statsService: IStats? =
        if (ServiceManager.isDeclared(ISTATS_INSTANCE_NAME)) {
            IStats.Stub.asInterface(ServiceManager.waitForDeclaredService(ISTATS_INSTANCE_NAME))
        } else {
            null
        }

    fun newSession(type: BiometricSourceType): Session = Session(type)

    /** Collects the stage latencies of one device entry unlock attempt. */
    class Session(type: BiometricSourceType) {
        var valid = false
        private val acquisitionDurationList = mutableListOf<Long>()
        private val acquiredInfoList = mutableListOf<Long>()
        private val modality =
            when (type) {
                BiometricSourceType.FACE -> BiometricsProtoEnums.MODALITY_FACE
                else -> BiometricsProtoEnums.MODALITY_FINGERPRINT
            }
        private var authenticationDuration = 0L
        private var exitKeyguardDuration = 0L
        private var fpsSensorType = FpsSensorType.UNKNOWN
        private var unlockAnimType = UnlockAnimType.NONE

        fun log(event: DeviceEntryUnlockEvent, duration: Long) {
            if (!valid) return
            when (event.stage) {
                DeviceEntryUnlockStage.STARTED ->
                    fpsSensorType =
                        when ((event as DeviceEntryUnlockEvent.Started).fpsSensorType) {
                            FingerprintSensorType.REAR -> FpsSensorType.REAR
                            FingerprintSensorType.UDFPS_ULTRASONIC -> FpsSensorType.UDFPS_ULTRASONIC
                            FingerprintSensorType.UDFPS_OPTICAL -> FpsSensorType.UDFPS_OPTICAL
                            FingerprintSensorType.POWER_BUTTON -> FpsSensorType.POWER_BUTTON
                            FingerprintSensorType.HOME_BUTTON -> FpsSensorType.HOME_BUTTON
                            else -> FpsSensorType.UNKNOWN
                        }
                DeviceEntryUnlockStage.HAL_ACQUISITION -> {
                    acquisitionDurationList.add(duration)
                    acquiredInfoList.add(
                        (event as DeviceEntryUnlockEvent.Acquired).authInfo.acquiredInfo.toLong()
                    )
                }
                DeviceEntryUnlockStage.HAL_AUTHENTICATED -> authenticationDuration = duration
                DeviceEntryUnlockStage.EXIT_KEYGUARD ->
                    unlockAnimType = mapUnlockAnimType(event as DeviceEntryUnlockEvent.ExitKeyguard)
                DeviceEntryUnlockStage.UNLOCKED -> exitKeyguardDuration = duration
                DeviceEntryUnlockStage.FAILED -> {
                    acquisitionDurationList.add(duration)
                    // A failed attempt has no acquired info.
                    acquiredInfoList.add(-1L)
                }
                else -> {}
            }
        }

        internal fun mapUnlockAnimType(event: DeviceEntryUnlockEvent.ExitKeyguard): UnlockAnimType {
            val fromWake = event.info.isWakeAndUnlockNotFromDream
            val toLauncher = event.unlockToLauncher
            return when {
                fromWake && toLauncher -> UnlockAnimType.WAKE_TO_LAUNCHER
                fromWake && !toLauncher -> UnlockAnimType.WAKE_TO_APP
                !fromWake && toLauncher -> UnlockAnimType.UNLOCK_TO_LAUNCHER
                else -> UnlockAnimType.UNLOCK_TO_APP
            }
        }

        /** Writes the atom once per valid session. */
        fun report() {
            if (!valid) return
            val atom =
                VendorAtom().apply {
                    reverseDomainName = ""
                    atomId = BIOMETRIC_DEVICE_ENTRY_UNLOCK_LATENCY_REPORTED
                    values =
                        arrayOf(
                            VendorAtomValue.intValue(modality),
                            VendorAtomValue.repeatedLongValue(
                                acquisitionDurationList.toLongArray()
                            ),
                            VendorAtomValue.longValue(authenticationDuration),
                            VendorAtomValue.longValue(exitKeyguardDuration),
                            VendorAtomValue.intValue(fpsSensorType.number),
                            VendorAtomValue.intValue(unlockAnimType.number),
                            VendorAtomValue.repeatedLongValue(acquiredInfoList.toLongArray()),
                        )
                }
            try {
                statsService?.reportVendorAtom(atom)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to log atom to IStats service!", e)
            }
            valid = false
        }
    }
}
