/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.lowlightclock

import com.android.systemui.lowlightclock.LowLightDisplayController
import com.google.hardware.pixel.display.IDisplay

/** Dims the low light clock through the display HAL's DBM (dim brightness mode). */
class LowLightDisplayControllerImpl(private val display: IDisplay) : LowLightDisplayController {
    override fun isDisplayBrightnessModeSupported(): Boolean =
        try {
            display.isDbmSupported()
        } catch (e: UnsupportedOperationException) {
            false
        }

    override fun setDisplayBrightnessModeEnabled(enabled: Boolean) {
        display.setDbmState(enabled)
    }
}
