/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.minmode.dagger

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.minmode.MinModeManager
import com.android.systemui.minmode.MinModeManagerImpl
import dagger.Module
import dagger.Provides
import java.util.Optional
import javax.inject.Provider

/** Tablet minmode binding: always the AOSP manager, in place of the phone's MinModeModule. */
@Module
object CommunalMinModeManagerModule {
    @Provides
    @SysUISingleton
    fun provideMinModeManager(
        minModeManager: Provider<MinModeManagerImpl>
    ): Optional<MinModeManager> = Optional.of(minModeManager.get())
}
