/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.dagger

import android.content.Context
import com.android.systemui.CoreStartable
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig
import com.android.systemui.keyguard.ui.view.LowLightLottieView
import com.google.android.systemui.keyguard.ActiveUnlockChipbarManager
import com.google.android.systemui.keyguard.RefreshRateRequesterBinder
import com.google.android.systemui.keyguard.data.quickaffordance.ThermometerQuickAffordanceConfig
import com.google.android.systemui.keyguard.ui.binder.LowLightFaceAnimationBinder
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet

// Stock binds these from its root modules; the module name is reconstructed.
@Module
interface KeyguardGoogleModule {
    @Binds
    @IntoMap
    @ClassKey(ActiveUnlockChipbarManager::class)
    fun bindActiveUnlockChipbarManager(manager: ActiveUnlockChipbarManager): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(RefreshRateRequesterBinder::class)
    fun bindRefreshRateRequesterBinder(binder: RefreshRateRequesterBinder): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(LowLightFaceAnimationBinder::class)
    fun bindLowLightFaceAnimationBinder(binder: LowLightFaceAnimationBinder): CoreStartable

    @Binds
    @IntoSet
    fun bindThermometerQuickAffordanceConfig(
        config: ThermometerQuickAffordanceConfig
    ): KeyguardQuickAffordanceConfig

    companion object {
        // r1 binds no LowLightLottieView; stock builds one from Context for
        // LowLightFaceAnimationBinder.
        @Provides
        fun provideLowLightLottieView(context: Context): LowLightLottieView =
            LowLightLottieView(context)
    }
}
