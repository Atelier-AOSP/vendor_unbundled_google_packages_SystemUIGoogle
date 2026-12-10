/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.actions

import android.content.Context
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.notifications.visualalerts.shared.PinnedStatus
import com.android.systemui.statusbar.notification.headsup.HeadsUpManager
import com.android.systemui.statusbar.notification.headsup.OnHeadsUpChangedListener
import com.google.android.systemui.columbus.gates.GateCompat
import com.google.android.systemui.columbus.gates.SilenceAlertsDisabledGate
import com.google.android.systemui.columbus.legacy.sensors.GestureSensor
import com.google.android.systemui.columbus.util.Listenable
import java.util.Optional
import java.util.concurrent.Executor
import javax.inject.Inject

@SysUISingleton
class UnpinNotifications
@Inject
constructor(
    context: Context,
    @SilenceAlertsDisabledGate private val silenceAlertsDisabled: GateCompat,
    headsUpManagerOptional: Optional<HeadsUpManager>,
    @Main executor: Executor,
) : Action(context, executor) {
    override val tag = "Columbus/UnpinNotif"
    override val availableOnLockscreen = true
    private val headsUpManager = headsUpManagerOptional.orElse(null)
    private var hasPinnedHeadsUp = false

    private val headsUpChangedListener =
        object : OnHeadsUpChangedListener {
            override fun onHeadsUpPinnedModeChanged(pinnedStatus: PinnedStatus) {
                hasPinnedHeadsUp = pinnedStatus.isPinned
                updateAvailable()
            }
        }

    private val gateListener = Listenable.Listener {
        if (silenceAlertsDisabled.isBlocking()) {
            headsUpManager?.removeListener(headsUpChangedListener)
        } else {
            headsUpManager?.addListener(headsUpChangedListener)
            hasPinnedHeadsUp = headsUpManager?.hasPinnedHeadsUp() ?: false
        }
    }

    init {
        if (headsUpManager == null) {
            Log.w(tag, "No HeadsUpManager")
        } else {
            silenceAlertsDisabled.registerListener(gateListener)
        }
        updateAvailable()
    }

    override fun onTrigger(detectionProperties: GestureSensor.DetectionProperties?) {
        headsUpManager?.unpinAll(true, "legacy UnpinNotifications")
    }

    private fun updateAvailable() {
        setAvailable(!silenceAlertsDisabled.isBlocking() && hasPinnedHeadsUp)
    }
}
