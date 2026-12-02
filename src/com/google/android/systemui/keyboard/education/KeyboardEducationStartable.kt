/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyboard.education

import android.content.res.Resources
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.keyboard.data.repository.KeyboardRepository
import com.android.systemui.log.DebugLogger.debugLog
import com.android.systemui.statusbar.policy.data.repository.UserSetupRepository
import com.google.android.systemui.res.R
import com.google.android.systemui.stylus.education.MaestroCompanionStarter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Starts the keyboard pairing education once the user is set up and a keyboard with education
 * support is connected.
 */
@SysUISingleton
class KeyboardEducationStartable
@Inject
constructor(
    @Application private val applicationScope: CoroutineScope,
    private val maestroCompanionStarter: MaestroCompanionStarter,
    keyboardRepository: KeyboardRepository,
    private val userSetupRepository: UserSetupRepository,
    @Main private val resources: Resources,
) : CoreStartable {

    private val keyboardWithEducationConnected: Flow<Boolean> =
        keyboardRepository.connectedKeyboards
            .map { keyboards ->
                keyboards.any {
                    it.vendorId == resources.getInteger(R.integer.education2_vendor_id) &&
                        it.productId == resources.getInteger(R.integer.education2_product_id)
                }
            }
            .distinctUntilChanged()

    override fun start() {
        applicationScope.launch {
            userSetupRepository.isUserSetUp
                .flatMapLatest { isUserSetUp ->
                    if (isUserSetUp) keyboardWithEducationConnected else emptyFlow()
                }
                .collect { connected ->
                    if (connected) {
                        // ??? The release DebugLogger drops the message, so it is not recoverable.
                        debugLog { "Starting keyboard education" }
                        maestroCompanionStarter.startMaestroCompanion(
                            MaestroCompanionStarter.Address.PAIR_EDUCATION_KEYBOARD
                        )
                    }
                }
        }
    }
}
