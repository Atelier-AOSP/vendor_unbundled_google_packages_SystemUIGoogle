/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup

import android.content.Intent
import android.content.res.Resources
import android.util.ArraySet
import com.android.systemui.broadcast.BroadcastSender
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.condition.Monitor
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Tells the configured packages that dock setup completed. */
class DockSetupCompletedCallback
@Inject
constructor(private val broadcastSender: BroadcastSender, @Main resources: Resources) :
    Monitor.Callback {

    private val packageNames: Set<String> =
        ArraySet(resources.getStringArray(R.array.config_dock_setup_completed_packages))

    override fun onConditionsChanged(allConditionsMet: Boolean) {
        if (!allConditionsMet) return
        for (packageName in packageNames) {
            broadcastSender.sendBroadcast(
                Intent(ACTION_DOCK_SETUP_COMPLETE).setPackage(packageName),
                PERMISSION_RUN_DOCK_SETUP,
            )
        }
    }

    private companion object {
        const val ACTION_DOCK_SETUP_COMPLETE = "com.google.android.docksetup.DOCK_SETUP_COMPLETE"
        const val PERMISSION_RUN_DOCK_SETUP =
            "com.google.android.settings.setup.dock.RUN_DOCK_SETUP"
    }
}
