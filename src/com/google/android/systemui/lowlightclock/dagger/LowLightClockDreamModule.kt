/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.lowlightclock.dagger

import android.content.res.Resources
import android.os.ServiceManager
import androidx.annotation.Nullable
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.lowlightclock.LowLightDisplayController
import com.google.android.systemui.lowlightclock.LowLightDisplayControllerImpl
import com.google.android.systemui.res.R
import com.google.hardware.pixel.display.IDisplay
import dagger.Module
import dagger.Provides

@Module
object LowLightClockDreamModule {
    /** Returns null when the display HAL is not declared. */
    @Provides
    @Nullable
    fun providesLowLightDisplayController(@Main resources: Resources): LowLightDisplayController? {
        val binder =
            ServiceManager.waitForDeclaredService(
                resources.getString(R.string.config_lowLightDisplayHalService)
            )
        return IDisplay.Stub.asInterface(binder)?.let { LowLightDisplayControllerImpl(it) }
    }
}
