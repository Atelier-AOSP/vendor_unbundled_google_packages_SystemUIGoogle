/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics

import android.hardware.biometrics.BiometricSourceType
import com.android.internal.util.LatencyTracker
import com.android.systemui.biometrics.data.repository.FingerprintPropertyRepository
import com.android.systemui.biometrics.plugins.AuthContextPlugins
import com.android.systemui.biometrics.ui.binder.DeviceEntryUnlockTrackerViewBinder
import com.android.systemui.keyguard.KeyguardUnlockAnimationController
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.biometrics.domain.BiometricUnlockTracker
import com.google.android.systemui.biometrics.domain.BiometricUnlockTrackerImpl
import com.google.android.systemui.biometrics.domain.DeviceEntryUnlockStateMachine
import com.google.android.systemui.biometrics.plugin.AuthContextPluginsImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.ElementsIntoSet

@Module
interface BiometricsGoogleModule {
    @Binds fun bindAuthContextPlugins(impl: AuthContextPluginsImpl): AuthContextPlugins

    @Binds
    fun bindDeviceEntryUnlockTrackerViewBinder(
        impl: DeviceEntryUnlockTrackerViewBinderGoogle
    ): DeviceEntryUnlockTrackerViewBinder

    companion object {
        /** One tracker per modality, each with its own state machine. */
        @Provides
        @ElementsIntoSet
        fun provideBiometricUnlockTrackers(
            latencyTracker: LatencyTracker,
            fingerprintPropertyRepository: FingerprintPropertyRepository,
            keyguardUnlockAnimationController: KeyguardUnlockAnimationController,
            secureSettings: SecureSettings,
        ): Set<BiometricUnlockTracker> =
            setOf(
                BiometricUnlockTrackerImpl(
                    BiometricSourceType.FACE,
                    latencyTracker,
                    DeviceEntryUnlockStateMachine(),
                    fingerprintPropertyRepository,
                    keyguardUnlockAnimationController,
                    secureSettings,
                ),
                BiometricUnlockTrackerImpl(
                    BiometricSourceType.FINGERPRINT,
                    latencyTracker,
                    DeviceEntryUnlockStateMachine(),
                    fingerprintPropertyRepository,
                    keyguardUnlockAnimationController,
                    secureSettings,
                ),
            )
    }
}
