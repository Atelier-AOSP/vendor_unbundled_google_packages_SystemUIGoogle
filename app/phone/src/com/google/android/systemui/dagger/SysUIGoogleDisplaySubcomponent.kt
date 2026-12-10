/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

import com.android.systemui.bundle.core.PerDisplayPodModuleCore
import com.android.systemui.bundle.phone.PerDisplayPodModulePhone
import com.android.systemui.display.dagger.DisplayId
import com.android.systemui.display.dagger.PerDisplayReferenceSystemUIModule
import com.android.systemui.display.dagger.PerDisplaySingleton
import com.android.systemui.display.dagger.PerDisplaySystemUIModule
import com.android.systemui.display.dagger.ReferenceSysUIDisplaySubcomponent
import dagger.BindsInstance
import dagger.Subcomponent

/**
 * Google subcomponent for SysUI classes that should be instantiated once per display.
 *
 * Extends [ReferenceSysUIDisplaySubcomponent] rather than only
 * [com.android.systemui.display.dagger.SystemUIDisplaySubcomponent]: AOSP code in this tree casts
 * the per-display subcomponents to the reference type.
 */
@PerDisplaySingleton
@Subcomponent(
    modules =
        [
            PerDisplaySystemUIModule::class,
            PerDisplayReferenceSystemUIModule::class,
            PerDisplayPodModuleCore::class,
            PerDisplayPodModulePhone::class,
        ]
)
interface SysUIGoogleDisplaySubcomponent : ReferenceSysUIDisplaySubcomponent {

    @Subcomponent.Factory
    interface Factory : ReferenceSysUIDisplaySubcomponent.Factory {
        override fun create(
            @BindsInstance @DisplayId displayId: Int
        ): SysUIGoogleDisplaySubcomponent
    }
}
