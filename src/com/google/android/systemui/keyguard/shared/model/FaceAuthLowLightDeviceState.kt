/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.shared.model

/** Device state the face HAL uses to decide whether low light illumination is allowed. */
data class FaceAuthLowLightDeviceState(
    val isDriving: Boolean?,
    val isBedtimeModeActive: Boolean?,
    val isManualDndModeActive: Boolean?,
    val isColorInversionActive: Boolean?,
    val isNightLightActive: Boolean?,
    val isGrayscaleActive: Boolean?,
)
