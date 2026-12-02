/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.clearcalling.ui.viewmodel

import android.content.Context
import com.android.internal.logging.UiEventLogger
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.volume.panel.component.button.ui.viewmodel.ButtonViewModel
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.google.android.systemui.res.R
import com.google.android.systemui.volume.panel.component.clearcalling.domain.interactor.ClearCallingInteractor
import com.google.android.systemui.volume.panel.ui.VolumePanelGoogleUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@VolumePanelScope
class ClearCallingViewModel
@Inject
constructor(
    private val context: Context,
    private val clearCallingInteractor: ClearCallingInteractor,
    @VolumePanelScope private val coroutineScope: CoroutineScope,
    private val uiEventLogger: UiEventLogger,
) {

    val buttonViewModel: StateFlow<ButtonViewModel?> =
        clearCallingInteractor.isClearCallingEnabled
            .map { isEnabled ->
                ButtonViewModel(
                    icon = Icon.Resource(R.drawable.ic_clear_calling, null),
                    label = context.getString(R.string.volume_panel_clear_calling_title),
                    isActive = isEnabled == true,
                )
            }
            .stateIn(coroutineScope, SharingStarted.Eagerly, null)

    fun setIsClearCallingEnabled(enabled: Boolean) {
        uiEventLogger.logWithPosition(
            VolumePanelGoogleUiEvent.VOLUME_PANEL_CLEAR_CALLING_TOGGLE_CLICKED,
            0,
            null,
            if (enabled) 1 else 0,
        )
        coroutineScope.launch { clearCallingInteractor.setClearCallingEnabled(enabled) }
    }
}
