/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.posturing.dagger

import android.content.Context
import android.service.dreams.Flags.communalPosturingInteractorRemoveSlidingWindow
import com.android.systemui.communal.posturing.dagger.PosturingModule as AospPosturingModule
import com.android.systemui.communal.posturing.data.repository.NoOpPosturingRepository
import com.android.systemui.communal.posturing.data.repository.PostureConfig
import com.android.systemui.communal.posturing.data.repository.PostureDetectionAlgorithm
import com.android.systemui.communal.posturing.data.repository.PosturingRepository
import com.android.systemui.communal.posturing.data.repository.PosturingRepositoryImpl
import com.android.systemui.communal.posturing.domain.interactor.LegacyPosturingInteractorImpl
import com.android.systemui.communal.posturing.domain.interactor.PosturingInteractor
import com.android.systemui.communal.posturing.domain.interactor.PosturingInteractorImpl
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.shared.system.ActivityManagerWrapper
import dagger.Module
import dagger.Provides
import javax.inject.Named
import javax.inject.Provider

/** Replaces the AOSP PosturingModule: no posture repository in the test harness. */
@Module
interface PosturingModule {

    companion object {
        @Provides
        fun providePosturingRepository(
            activityManagerWrapper: ActivityManagerWrapper,
            noOpImplProvider: Provider<NoOpPosturingRepository>,
            implProvider: Provider<PosturingRepositoryImpl>,
        ): PosturingRepository =
            if (activityManagerWrapper.isRunningInTestHarness) {
                noOpImplProvider.get()
            } else {
                implProvider.get()
            }

        // Stock CP4A builds communal_posturing_interactor_remove_sliding_window as read-only
        // false, so it always takes the legacy interactor.
        @SysUISingleton
        @Provides
        fun providePosturingInteractor(
            legacy: Provider<LegacyPosturingInteractorImpl>,
            instant: Provider<PosturingInteractorImpl>,
        ): PosturingInteractor =
            if (communalPosturingInteractorRemoveSlidingWindow()) {
                instant.get()
            } else {
                legacy.get()
            }

        @Provides
        fun providePostureConfig(
            @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_FLAT_ANGLE_TH)
            flatAngleThreshold: Int,
            @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_UPRIGHT_ANGLE_TH)
            uprightAngleThreshold: Int,
        ): PostureConfig =
            AospPosturingModule.providePostureConfig(flatAngleThreshold, uprightAngleThreshold)

        @Provides
        @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_FLAT_ANGLE_TH)
        fun providePostureDetectionFlatAngleThreshold(context: Context): Int =
            AospPosturingModule.providePostureDetectionFlatAngleThreshold(context)

        @Provides
        @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_UPRIGHT_ANGLE_TH)
        fun providePostureDetectionUprightAngleThreshold(context: Context): Int =
            AospPosturingModule.providePostureDetectionUprightAngleThreshold(context)
    }
}
