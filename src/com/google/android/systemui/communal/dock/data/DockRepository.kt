/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.log.table.logDiffsForTable
import com.google.android.systemui.communal.dock.dagger.DockModule
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/** Whether the device sits in a dock. */
interface DockRepository {
    val docked: StateFlow<Boolean>
}

/** Follows the dock state through the sticky [Intent.ACTION_DOCK_EVENT] broadcast. */
@SysUISingleton
class DockRepositoryImpl
@Inject
constructor(
    private val context: Context,
    @Application scope: CoroutineScope,
    @Named(DockModule.DOCK_TABLE_LOG) tableLogBuffer: TableLogBuffer,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    broadcastDispatcher: BroadcastDispatcher,
) : DockRepository {

    override val docked: StateFlow<Boolean> =
        broadcastDispatcher
            .broadcastFlow(IntentFilter(Intent.ACTION_DOCK_EVENT)) { intent, _ -> isDocked(intent) }
            .onStart {
                val intent =
                    withContext(backgroundDispatcher) {
                        context.registerReceiver(null, IntentFilter(Intent.ACTION_DOCK_EVENT))
                    }
                emit(isDocked(intent))
            }
            .distinctUntilChanged()
            .logDiffsForTable(tableLogBuffer, columnName = "docked", initialValue = false)
            .stateIn(scope, SharingStarted.Eagerly, false)

    private fun isDocked(intent: Intent?): Boolean =
        (intent?.getIntExtra(Intent.EXTRA_DOCK_STATE, Intent.EXTRA_DOCK_STATE_UNDOCKED)
            ?: Intent.EXTRA_DOCK_STATE_UNDOCKED) != Intent.EXTRA_DOCK_STATE_UNDOCKED
}
