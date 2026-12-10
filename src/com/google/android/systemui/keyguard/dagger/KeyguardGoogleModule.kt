/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.dagger

import com.android.systemui.CoreStartable
import com.android.systemui.keyguard.ui.composable.DeviceEntryOverlay
import com.google.android.systemui.keyguard.ActiveUnlockChipbarManager
import com.google.android.systemui.keyguard.RefreshRateRequesterBinder
import com.google.android.systemui.keyguard.data.repository.FaceAuthLowLightRepository
import com.google.android.systemui.keyguard.data.repository.FaceAuthLowLightRepositoryImpl
import com.google.android.systemui.keyguard.domain.interactor.FaceAuthLowLightAnimationInteractor
import com.google.android.systemui.keyguard.ui.composable.FaceAuthLowLightOverlay
import dagger.Binds
import dagger.Module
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
    fun bindFaceAuthLowLightRepository(
        impl: FaceAuthLowLightRepositoryImpl
    ): FaceAuthLowLightRepository

    @Binds
    @IntoMap
    @ClassKey(FaceAuthLowLightAnimationInteractor::class)
    fun bindFaceAuthLowLightAnimationInteractor(
        interactor: FaceAuthLowLightAnimationInteractor
    ): CoreStartable

    @Binds
    @IntoSet
    fun bindFaceAuthLowLightOverlay(overlay: FaceAuthLowLightOverlay): DeviceEntryOverlay
}
