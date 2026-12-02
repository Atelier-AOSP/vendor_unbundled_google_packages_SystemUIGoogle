/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.clearcalling.domain.interactor

import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.google.android.systemui.volume.panel.component.clearcalling.data.repository.ClearCallingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@VolumePanelScope
class ClearCallingInteractor
@Inject
constructor(private val clearCallingRepository: ClearCallingRepository) {

    val isClearCallingEnabled: StateFlow<Boolean?>
        get() = clearCallingRepository.clearCallingStateUpdate

    suspend fun isClearCallingAvailable(): Boolean =
        clearCallingRepository.isClearCallingAvailable()

    suspend fun setClearCallingEnabled(enabled: Boolean) {
        clearCallingRepository.setClearCallingEnabled(enabled)
    }
}
