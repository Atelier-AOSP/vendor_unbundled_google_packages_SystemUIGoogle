/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor

import android.os.UserHandle
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileDataInteractor
import com.android.systemui.qs.tiles.base.domain.model.DataUpdateTrigger
import com.android.systemui.statusbar.quickactions.av.domain.interactor.DesktopEffectInteractor
import com.android.systemui.statusbar.quickactions.av.shared.model.DesktopEffectModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/** Provides the desktop effects state for the tile and applies changes made in its dialog. */
class DesktopEffectsTileDataInteractor
@Inject
constructor(private val desktopEffectInteractor: DesktopEffectInteractor) :
    QSTileDataInteractor<DesktopEffectModel> {

    override fun tileData(
        user: UserHandle,
        triggers: Flow<DataUpdateTrigger>,
    ): Flow<DesktopEffectModel> = tileData(user.identifier)

    fun tileData(userId: Int): Flow<DesktopEffectModel> =
        desktopEffectInteractor.effectsForUser(userId).distinctUntilChanged()

    suspend fun getCurrentTileModel(userId: Int): DesktopEffectModel =
        desktopEffectInteractor.effectsForUser(userId).first()

    // Stock compiles availability to false, so the tile is never offered.
    override fun availability(user: UserHandle): Flow<Boolean> = flowOf(false)

    suspend fun setCameraEffects(userId: Int, model: DesktopEffectModel) {
        desktopEffectInteractor.setPortraitRelight(model.portraitRelight, userId)
        desktopEffectInteractor.setFaceRetouch(model.faceRetouch, userId)
        desktopEffectInteractor.setBlurLevel(model.blurLevel, userId)
        desktopEffectInteractor.setCameraFraming(model.cameraFraming, userId)
    }

    suspend fun setStudioMic(userId: Int, enabled: Boolean) {
        desktopEffectInteractor.setStudioMic(enabled, userId)
    }
}
