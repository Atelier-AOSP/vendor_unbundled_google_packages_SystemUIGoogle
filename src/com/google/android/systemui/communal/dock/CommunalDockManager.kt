/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dock.DockManager
import com.google.android.systemui.communal.dock.data.DockRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/** [DockManager] for the tablet dock: docked means hidden, and alignment is always unknown. */
@SysUISingleton
class CommunalDockManager
@Inject
constructor(
    private val dockRepository: DockRepository,
    @Application private val applicationScope: CoroutineScope,
) : DockManager {

    private val dockEventListeners = mutableMapOf<DockManager.DockEventListener, Job>()

    private val dockState: Flow<Int> =
        dockRepository.docked.map { docked ->
            if (docked) DockManager.STATE_DOCKED_HIDE else DockManager.STATE_NONE
        }

    override fun addListener(callback: DockManager.DockEventListener) {
        if (dockEventListeners.containsKey(callback)) return
        dockEventListeners[callback] = applicationScope.launch {
            yield()
            dockState.collect { callback.onEvent(it) }
        }
    }

    override fun removeListener(callback: DockManager.DockEventListener) {
        dockEventListeners[callback]?.cancel()
        dockEventListeners.remove(callback)
    }

    override fun addAlignmentStateListener(listener: DockManager.AlignmentStateListener) {
        listener.onAlignmentStateChanged(DockManager.ALIGN_STATE_UNKNOWN)
    }

    override fun removeAlignmentStateListener(listener: DockManager.AlignmentStateListener) {}

    override fun isDocked(): Boolean = dockRepository.docked.value

    override fun isHidden(): Boolean = isDocked()
}
