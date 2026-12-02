/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.clearcalling.domain

import com.android.internal.logging.UiEventLogger
import com.android.settingslib.volume.domain.interactor.AudioModeInteractor
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.google.android.systemui.volume.panel.component.clearcalling.domain.interactor.ClearCallingInteractor
import com.google.android.systemui.volume.panel.component.shared.availabilitycriteria.GoogleComponentAvailabilityCriteria
import com.google.android.systemui.volume.panel.ui.VolumePanelGoogleUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn

/** Shows the Clear Calling toggle during calls when DC-Service supports it. */
@VolumePanelScope
class ClearCallingAvailabilityCriteria
@Inject
constructor(
    googleComponentAvailabilityCriteria: GoogleComponentAvailabilityCriteria,
    audioModeInteractor: AudioModeInteractor,
    clearCallingInteractor: ClearCallingInteractor,
    @VolumePanelScope scope: CoroutineScope,
    uiEventLogger: UiEventLogger,
) : ComponentAvailabilityCriteria {

    private val availability =
        combine(
                googleComponentAvailabilityCriteria.isAvailable(),
                audioModeInteractor.isOngoingCall,
            ) { isGoogleAvailable, isOngoingCall ->
                isGoogleAvailable &&
                    isOngoingCall &&
                    clearCallingInteractor.isClearCallingAvailable()
            }
            .distinctUntilChanged()
            .onEach { isAvailable ->
                uiEventLogger.log(
                    if (isAvailable)
                        VolumePanelGoogleUiEvent.VOLUME_PANEL_CLEAR_CALLING_TOGGLE_SHOWN
                    else VolumePanelGoogleUiEvent.VOLUME_PANEL_CLEAR_CALLING_TOGGLE_GONE
                )
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 1)

    override fun isAvailable(): Flow<Boolean> = availability
}
