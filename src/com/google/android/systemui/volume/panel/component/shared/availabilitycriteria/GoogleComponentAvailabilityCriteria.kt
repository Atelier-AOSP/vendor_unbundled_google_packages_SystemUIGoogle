/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.shared.availabilitycriteria

import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Whether the Google-only volume panel behavior applies. */
@VolumePanelScope
class GoogleComponentAvailabilityCriteria @Inject constructor() : ComponentAvailabilityCriteria {

    override fun isAvailable(): Flow<Boolean> = flowOf(true)
}
