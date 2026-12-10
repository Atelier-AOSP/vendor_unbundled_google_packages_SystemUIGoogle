/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

import android.accounts.AccountManager
import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.display.dagger.SystemUIDisplaySubcomponent
import com.android.systemui.dock.DockManager
import com.google.android.systemui.dreamliner.DockObserver
import com.google.android.systemui.minmode.MinModeModule
import dagger.Binds
import dagger.Module
import dagger.Provides

/**
 * Phone bindings that SystemUITitan replaces with its own: the display subcomponent, the dock,
 * minmode and the account manager. Stock SystemUITitan includes SystemUIGoogleModule too, so these
 * can't live there.
 */
// ??? The name is reconstructed; stock inlined the module.
@Module(
    includes = [MinModeModule::class],
    subcomponents = [SysUIGoogleDisplaySubcomponent::class],
)
interface SystemUIGooglePhoneModule {
    @Binds
    fun bindSystemUIDisplaySubcomponentFactory(
        factory: SysUIGoogleDisplaySubcomponent.Factory
    ): SystemUIDisplaySubcomponent.Factory

    @Binds fun bindDockManager(dockObserver: DockObserver): DockManager

    companion object {
        @Provides
        @SysUISingleton
        fun provideAccountManager(context: Context): AccountManager = AccountManager.get(context)
    }
}
