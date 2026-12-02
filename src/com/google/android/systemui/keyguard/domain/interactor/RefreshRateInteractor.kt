/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import com.android.systemui.biometrics.AuthController
import com.android.systemui.bouncer.domain.interactor.AlternateBouncerInteractor
import com.android.systemui.keyguard.data.repository.BiometricSettingsRepository
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class RefreshRateInteractor
@Inject
constructor(
    biometricSettingsRepository: BiometricSettingsRepository,
    keyguardInteractor: KeyguardInteractor,
    private val alternateBouncerInteractor: AlternateBouncerInteractor,
    private val authController: AuthController,
) {
    /** Whether fingerprint is enrolled and keyguard or the alternate bouncer is showing. */
    val requestOverridingMaxRefreshRate: Flow<Boolean> =
        biometricSettingsRepository.isFingerprintEnrolledAndEnabled.flatMapLatest { enabled ->
            if (enabled) {
                combine(
                    keyguardInteractor.isKeyguardVisible,
                    alternateBouncerInteractor.isVisible,
                ) { keyguardVisible, alternateBouncerVisible ->
                    keyguardVisible || alternateBouncerVisible
                }
            } else {
                flowOf(false)
            }
        }

    fun requestMaxRefreshRate(request: Boolean) {
        authController.requestMaxRefreshRate(request)
    }
}
