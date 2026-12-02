/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.clearcalling.data.repository

import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.google.android.settingslib.dcservice.DcServiceClient
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Clear Calling state, read from and written to DC-Service. */
interface ClearCallingRepository {

    /** Whether Clear Calling is on, or null when DC-Service didn't answer. */
    val clearCallingStateUpdate: StateFlow<Boolean?>

    suspend fun isClearCallingAvailable(): Boolean

    suspend fun setClearCallingEnabled(enabled: Boolean)
}

@VolumePanelScope
class ClearCallingRepositoryImpl
@Inject
constructor(
    private val dcServiceClient: DcServiceClient,
    @VolumePanelScope coroutineScope: CoroutineScope,
    @Background private val backgroundCoroutineContext: CoroutineContext,
) : ClearCallingRepository {

    private val mutableClearCallingStateUpdate = MutableStateFlow<Boolean?>(null)

    override val clearCallingStateUpdate: StateFlow<Boolean?>
        get() = mutableClearCallingStateUpdate.asStateFlow()

    init {
        coroutineScope.launch(backgroundCoroutineContext) {
            mutableClearCallingStateUpdate.value = dcServiceClient.getClearCallingEnableState()
        }
    }

    override suspend fun isClearCallingAvailable(): Boolean =
        withContext(backgroundCoroutineContext) { dcServiceClient.isClearCallingAvailable() }

    override suspend fun setClearCallingEnabled(enabled: Boolean) {
        withContext(backgroundCoroutineContext) {
            mutableClearCallingStateUpdate.value =
                dcServiceClient.setClearCallingEnableState(enabled)
        }
    }
}
