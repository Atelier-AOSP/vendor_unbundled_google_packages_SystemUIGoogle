/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.viewmodel

import android.graphics.Point
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.keyguard.domain.interactor.BurnInInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTouchHandlingInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.BurnInModel
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.res.R as AR
import com.google.android.systemui.keyguard.domain.interactor.AmbientIndicationInteractor
import com.google.android.systemui.keyguard.shared.AmbientIndicationMusic
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class KeyguardAmbientIndicationViewModel
@Inject
constructor(
    ambientIndicationInteractor: AmbientIndicationInteractor,
    burnInInteractor: BurnInInteractor,
    keyguardTouchHandlingInteractor: KeyguardTouchHandlingInteractor,
    keyguardTransitionInteractor: KeyguardTransitionInteractor,
    @Background private val bgCoroutineContext: CoroutineContext,
    @Main private val mainDispatcher: CoroutineDispatcher,
) {
    val ambientIndicationMusicState: StateFlow<AmbientIndicationMusic?> =
        ambientIndicationInteractor.ambientMusicState

    val reverseChargingMessage: StateFlow<String> =
        ambientIndicationInteractor.reverseChargingMessage

    val wirelessChargingMessage: StateFlow<String> =
        ambientIndicationInteractor.wirelessChargingMessage

    val lastSceneTapPosition: StateFlow<Point?> =
        keyguardTouchHandlingInteractor.lastSceneTapPosition

    private val burnIn: Flow<BurnInModel> =
        combine(
                burnInInteractor.burnIn(
                    xDimenResourceId = AR.dimen.burn_in_prevention_offset_x,
                    yDimenResourceId = AR.dimen.default_burn_in_prevention_offset,
                ),
                keyguardTransitionInteractor.transitionValue(KeyguardState.AOD),
            ) { burnIn, aodFactor ->
                BurnInModel(
                    translationX = (burnIn.translationX * aodFactor).toInt(),
                    translationY = (burnIn.translationY * aodFactor).toInt(),
                    scale = burnIn.scale,
                    scaleClockOnly = burnIn.scaleClockOnly,
                )
            }
            .distinctUntilChanged()
            .flowOn(bgCoroutineContext)

    val indicationAreaTranslationX: Flow<Float> =
        burnIn.map { it.translationX.toFloat() }.flowOn(mainDispatcher)

    val indicationAreaTranslationY: Flow<Float> =
        burnIn.map { it.translationY.toFloat() }.flowOn(mainDispatcher)
}
