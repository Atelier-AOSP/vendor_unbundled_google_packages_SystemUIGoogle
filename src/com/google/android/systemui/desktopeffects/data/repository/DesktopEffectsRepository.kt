/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.desktopeffects.data.repository

import android.media.AudioManager
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.statusbar.quickactions.av.domain.interactor.DesktopEffectInteractor
import com.android.systemui.statusbar.quickactions.av.shared.model.BlurLevel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

/** Applies desktop effect setting changes to the camera and microphone pipelines. */
@SysUISingleton
class DesktopEffectsRepository
@Inject
constructor(
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @Background backgroundScope: CoroutineScope,
    private val audioManager: AudioManager,
    desktopEffectInteractor: DesktopEffectInteractor,
) : CoreStartable {

    init {
        desktopEffectInteractor.model
            .map {
                CameraEffectModel(
                    portraitRelight = it.portraitRelight,
                    faceRetouch = it.faceRetouch,
                    autoFraming = it.cameraFraming,
                    blurLevel = it.blurLevel,
                )
            }
            .distinctUntilChanged()
            .drop(1)
            .onEach {
                withContext(backgroundDispatcher) {
                    // ??? Stock also injects a nullable IVideoChatManager (provided as null) and
                    // hands it the camera effects here; R8 removed the type and the call.
                }
            }
            .launchIn(backgroundScope)

        desktopEffectInteractor.model
            .map { it.studioMic }
            .distinctUntilChanged()
            .drop(1)
            .onEach { audioManager.setParameters("$VOICE_ISOLATION_PARAMETER=$it") }
            .launchIn(backgroundScope)
    }

    override fun start() {}

    private data class CameraEffectModel(
        val portraitRelight: Boolean,
        val faceRetouch: Boolean,
        val autoFraming: Boolean,
        val blurLevel: BlurLevel,
    )

    private companion object {
        const val VOICE_ISOLATION_PARAMETER = "dras.input.voice_isolation"
    }
}
