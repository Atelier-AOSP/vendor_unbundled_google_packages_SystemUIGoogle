/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard

import android.app.StatusBarManager.SESSION_KEYGUARD
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.keyguard.KeyguardUpdateMonitorCallback
import com.android.keyguard.TrustGrantFlags
import com.android.systemui.CoreStartable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.shared.model.Text
import com.android.systemui.common.shared.model.TintedIcon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dynamiccolors.R as DynamicColorsR
import com.android.systemui.log.SessionTracker
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.KeyguardStateController
import com.android.systemui.temporarydisplay.ViewPriority
import com.android.systemui.temporarydisplay.chipbar.ChipbarCoordinator
import com.android.systemui.temporarydisplay.chipbar.ChipbarInfo
import com.android.systemui.util.settings.GlobalSettings
import javax.inject.Inject

/** Shows a chipbar with the trust agent's message when a watch unlocks the device. */
@SysUISingleton
class ActiveUnlockChipbarManager
@Inject
constructor(
    private val keyguardUpdateMonitor: KeyguardUpdateMonitor,
    private val chipbarCoordinator: ChipbarCoordinator,
    private val keyguardStateController: KeyguardStateController,
    private val globalSettings: GlobalSettings,
    private val sessionTracker: SessionTracker,
) : CoreStartable {

    // Empty in stock as well.
    private val keyguardStateControllerCallback =
        object : KeyguardStateController.Callback {
            override fun onKeyguardShowingChanged() {}
        }

    private val keyguardUpdateMonitorCallback =
        object : KeyguardUpdateMonitorCallback() {
            override fun onTrustGrantedForCurrentUser(
                dismissKeyguard: Boolean,
                newlyUnlocked: Boolean,
                flags: TrustGrantFlags,
                message: String?,
            ) {
                if (message.isNullOrEmpty() || !newlyUnlocked) {
                    return
                }
                if (globalSettings.getInt(CHIP_ALL_WATCH_UNLOCKS, 0) == 0 && !dismissKeyguard) {
                    return
                }
                chipbarCoordinator.displayView(
                    ChipbarInfo(
                        startIcon =
                            TintedIcon(
                                Icon.Resource(R.drawable.ic_watch, contentDescription = null),
                                DynamicColorsR.color.materialColorOnSecondaryFixed,
                            ),
                        text = Text.Loaded(message),
                        endItem = null,
                        windowTitle = "Unlock Chip",
                        wakeReason = "UNLOCK_CHIP",
                        timeoutMs = globalSettings.getInt(CHIP_DURATION, DEFAULT_CHIP_DURATION_MS),
                        id = "active_unlock",
                        // The call site reads NORMAL, but the CP2A ChipbarInfo constructor it
                        // goes through hard-codes CRITICAL; keep what stock shows.
                        priority = ViewPriority.CRITICAL,
                        instanceId = sessionTracker.getSessionId(SESSION_KEYGUARD),
                    )
                )
            }
        }

    override fun start() {
        keyguardStateController.addCallback(keyguardStateControllerCallback)
        keyguardUpdateMonitor.registerCallback(keyguardUpdateMonitorCallback)
    }

    private companion object {
        const val CHIP_ALL_WATCH_UNLOCKS = "chip_all_watch_unlocks"
        const val CHIP_DURATION = "chip_duration"
        const val DEFAULT_CHIP_DURATION_MS = 1500
    }
}
