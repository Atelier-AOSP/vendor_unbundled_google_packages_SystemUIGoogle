/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import com.google.android.systemui.biometrics.DeviceEntryUnlockStage

class DeviceEntryUnlockStateMachine {
    var current = DeviceEntryUnlockStage.UNKNOWN
        private set

    /** Moves to [next] and returns whether that is a valid transition from the current stage. */
    fun tryTransitTo(next: DeviceEntryUnlockStage): Boolean =
        when (next) {
            DeviceEntryUnlockStage.CANCELED -> {
                current = DeviceEntryUnlockStage.CANCELED
                true
            }
            DeviceEntryUnlockStage.HAL_ACQUISITION ->
                if (
                    current == DeviceEntryUnlockStage.STARTED ||
                        current == DeviceEntryUnlockStage.HAL_ACQUISITION
                ) {
                    current = DeviceEntryUnlockStage.HAL_ACQUISITION
                    true
                } else {
                    false
                }
            DeviceEntryUnlockStage.HAL_AUTHENTICATED ->
                if (
                    current == DeviceEntryUnlockStage.HAL_ACQUISITION ||
                        current == DeviceEntryUnlockStage.STOPPED
                ) {
                    current = DeviceEntryUnlockStage.HAL_AUTHENTICATED
                    true
                } else {
                    false
                }
            DeviceEntryUnlockStage.EXIT_KEYGUARD ->
                if (current == DeviceEntryUnlockStage.HAL_AUTHENTICATED) {
                    current = DeviceEntryUnlockStage.EXIT_KEYGUARD
                    true
                } else {
                    false
                }
            DeviceEntryUnlockStage.STARTED -> {
                val valid =
                    current in
                        setOf(
                            DeviceEntryUnlockStage.UNKNOWN,
                            DeviceEntryUnlockStage.CANCELED,
                            DeviceEntryUnlockStage.STOPPED,
                            DeviceEntryUnlockStage.UNLOCKED,
                        )
                current = DeviceEntryUnlockStage.STARTED
                valid
            }
            DeviceEntryUnlockStage.STOPPED ->
                if (current != DeviceEntryUnlockStage.HAL_AUTHENTICATED) {
                    current = DeviceEntryUnlockStage.STOPPED
                    true
                } else {
                    false
                }
            DeviceEntryUnlockStage.UNKNOWN -> false
            DeviceEntryUnlockStage.UNLOCKED -> {
                val valid = current == DeviceEntryUnlockStage.EXIT_KEYGUARD
                current = DeviceEntryUnlockStage.UNLOCKED
                valid
            }
            // A failed attempt keeps the session in HAL_ACQUISITION.
            DeviceEntryUnlockStage.FAILED -> current == DeviceEntryUnlockStage.HAL_ACQUISITION
        }
}
