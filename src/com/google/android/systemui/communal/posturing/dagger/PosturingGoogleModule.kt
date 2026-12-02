/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.posturing.dagger

import android.content.Context
import com.android.systemui.Flags.aospPostureDetection
import com.android.systemui.communal.posturing.dagger.PosturingModule
import com.android.systemui.communal.posturing.data.repository.NoOpPosturingRepository
import com.android.systemui.communal.posturing.data.repository.PostureDetectionAlgorithm
import com.android.systemui.communal.posturing.data.repository.PosturingRepository
import com.android.systemui.communal.posturing.data.repository.PosturingRepositoryImpl
import com.android.systemui.shared.system.ActivityManagerWrapper
import com.google.android.systemui.communal.posturing.data.repository.CapoCHRERepository
import dagger.Module
import dagger.Provides
import javax.inject.Named
import javax.inject.Provider

/**
 * Replaces the AOSP [PosturingModule]: the CHRE capo detector stands in for the AOSP accelerometer
 * algorithm when aosp_posture_detection is off. The module name is reconstructed.
 */
@Module
object PosturingGoogleModule {
    // CP2A builds aosp_posture_detection as a read-only true flag, so R8 left only the test
    // harness check and the AOSP implementation; where the flag check sat is reconstructed.
    @Provides
    fun providePosturingRepository(
        activityManagerWrapper: ActivityManagerWrapper,
        noOpImplProvider: Provider<NoOpPosturingRepository>,
        aospImplProvider: Provider<PosturingRepositoryImpl>,
        capoImplProvider: Provider<CapoCHRERepository>,
    ): PosturingRepository =
        when {
            activityManagerWrapper.isRunningInTestHarness -> noOpImplProvider.get()
            aospPostureDetection() -> aospImplProvider.get()
            else -> capoImplProvider.get()
        }

    @Provides
    @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_FLAT_ANGLE_TH)
    fun providePostureDetectionFlatAngleThreshold(context: Context): Int =
        PosturingModule.providePostureDetectionFlatAngleThreshold(context)

    @Provides
    @Named(PostureDetectionAlgorithm.POSTURE_DETECTION_UPRIGHT_ANGLE_TH)
    fun providePostureDetectionUprightAngleThreshold(context: Context): Int =
        PosturingModule.providePostureDetectionUprightAngleThreshold(context)
}
