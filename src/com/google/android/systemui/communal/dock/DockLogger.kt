/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock

import com.android.systemui.log.LogBuffer
import com.android.systemui.log.core.LogLevel
import com.google.android.systemui.communal.dock.dagger.DockModule
import javax.inject.Inject
import javax.inject.Named

/** Logs the timeout-to-dock-user state to the dock log buffer. */
class DockLogger @Inject constructor(@Named(DockModule.DOCK_LOG) private val buffer: LogBuffer) {

    fun d(message: String) {
        buffer.log(TAG, LogLevel.DEBUG, message)
    }

    fun w(message: String) {
        buffer.log(TAG, LogLevel.WARNING, message)
    }

    private companion object {
        const val TAG = "TimeoutToDockUser"
    }
}
