/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.actions

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import com.android.internal.app.AssistUtils
import com.android.internal.logging.UiEventLogger
import com.android.systemui.assist.AssistManager
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.settings.UserTracker
import com.android.systemui.shade.ShadeController
import com.google.android.systemui.assist.AssistManagerGoogle
import com.google.android.systemui.columbus.ColumbusEvent
import com.google.android.systemui.columbus.legacy.ColumbusContentObserver
import com.google.android.systemui.columbus.legacy.sensors.GestureSensor
import dagger.Lazy
import java.util.concurrent.Executor
import javax.inject.Inject

@SysUISingleton
class LaunchOpa
@Inject
constructor(
    context: Context,
    private val userTracker: UserTracker,
    private val shadeController: ShadeController,
    assistManager: AssistManager,
    private val keyguardManager: Lazy<KeyguardManager>,
    contentObserverFactory: ColumbusContentObserver.Factory,
    private val uiEventLogger: UiEventLogger,
    @Main executor: Executor,
) : Action(context, executor) {
    override val tag = "Columbus/LaunchOpa"

    private val assistManager = assistManager as? AssistManagerGoogle

    private var isAssistantAvailable = readAssistantAvailable()

    init {
        contentObserverFactory
            .create(Settings.Secure.getUriFor(Settings.Secure.ASSISTANT)) {
                isAssistantAvailable = readAssistantAvailable()
                setAvailable(isAssistantAvailable)
            }
            .activate()
        setAvailable(isAssistantAvailable)
    }

    override val availableOnLockscreen = true

    override val availableOnScreenOff = true

    override fun onTrigger(detectionProperties: GestureSensor.DetectionProperties?) {
        uiEventLogger.log(ColumbusEvent.COLUMBUS_INVOKED_ASSISTANT)
        shadeController.cancelExpansionAndCollapseShade()
        val bundle =
            Bundle().apply {
                putInt(
                    TRIGGERED_BY,
                    if (keyguardManager.get().isKeyguardLocked) {
                        TRIGGERED_BY_QUICK_TAP_LOCKED
                    } else {
                        TRIGGERED_BY_QUICK_TAP_UNLOCKED
                    },
                )
                putLong(LATENCY_ID, detectionProperties?.actionId ?: 0)
                putInt(
                    AssistUtils.INVOCATION_TYPE_KEY,
                    AssistUtils.INVOCATION_TYPE_PHYSICAL_GESTURE,
                )
            }
        assistManager?.startAssist(bundle)
    }

    private fun readAssistantAvailable() =
        Settings.Secure.getStringForUser(
            context.contentResolver,
            Settings.Secure.ASSISTANT,
            userTracker.userId,
        ) != null

    override fun toString(): String =
        super.toString() + " [isAssistantAvailable -> $isAssistantAvailable]"

    private companion object {
        const val TRIGGERED_BY = "triggered_by"
        const val TRIGGERED_BY_QUICK_TAP_UNLOCKED = 119
        const val TRIGGERED_BY_QUICK_TAP_LOCKED = 120
        const val LATENCY_ID = "latency_id"
    }
}
