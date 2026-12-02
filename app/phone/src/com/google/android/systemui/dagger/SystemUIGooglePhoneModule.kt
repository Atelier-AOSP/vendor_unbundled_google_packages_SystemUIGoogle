/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

import com.android.systemui.display.dagger.SystemUIDisplaySubcomponent
import com.android.systemui.dock.DockManager
import com.google.android.systemui.dreamliner.DockObserver
import com.google.android.systemui.minmode.MinModeModule
import dagger.Binds
import dagger.Module

/**
 * Phone bindings that SystemUITitan replaces with its own: the display subcomponent, the dock and
 * minmode. Stock SystemUITitan includes SystemUIGoogleModule too, so these can't live there.
 */
// ??? The name is reconstructed; stock inlined the module.
@Module(
    includes = [MinModeModule::class],
    subcomponents = [SystemUIGoogleDisplaySubcomponent::class],
)
interface SystemUIGooglePhoneModule {
    @Binds
    fun bindSystemUIDisplaySubcomponentFactory(
        factory: SystemUIGoogleDisplaySubcomponent.Factory
    ): SystemUIDisplaySubcomponent.Factory

    @Binds fun bindDockManager(dockObserver: DockObserver): DockManager
}
