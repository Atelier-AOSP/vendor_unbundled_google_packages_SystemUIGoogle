/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics

enum class DeviceEntryUnlockStage {
    CANCELED,
    HAL_ACQUISITION,
    HAL_AUTHENTICATED,
    EXIT_KEYGUARD,
    STARTED,
    STOPPED,
    UNKNOWN,
    UNLOCKED,
    FAILED,
}
