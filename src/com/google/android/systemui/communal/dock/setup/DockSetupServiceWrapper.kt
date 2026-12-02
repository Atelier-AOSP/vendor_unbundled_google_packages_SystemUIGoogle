/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup

import android.os.Message
import android.os.Messenger
import android.util.Log

/** Sends messages to the dock setup service. */
class DockSetupServiceWrapper(private val messenger: Messenger) {

    fun callThroughService(message: Message) {
        try {
            messenger.send(message)
        } catch (e: Exception) {
            Log.e(TAG, "Caught exception from DockSetupService", e)
        }
    }

    private companion object {
        const val TAG = "DockSetupServiceWrapper"
    }
}
