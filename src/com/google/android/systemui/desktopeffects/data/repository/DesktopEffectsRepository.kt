/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.desktopeffects.data.repository

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.statusbar.quickactions.av.domain.interactor.DesktopEffectInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

/** Applies desktop effect setting changes to the camera pipeline. */
@SysUISingleton
class DesktopEffectsRepository
@Inject
constructor(
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @Background backgroundScope: CoroutineScope,
    desktopEffectInteractor: DesktopEffectInteractor,
) : CoreStartable {

    init {
        desktopEffectInteractor.model
            .drop(1)
            .onEach {
                withContext(backgroundDispatcher) {
                    // ??? Stock also injects a nullable IVideoChatManager (provided as null) and
                    // hands it the camera effects here; R8 removed the type and the call.
                }
            }
            .launchIn(backgroundScope)
    }

    override fun start() {}
}
