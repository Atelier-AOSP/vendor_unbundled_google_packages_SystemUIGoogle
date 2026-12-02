/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist

import android.content.Context
import android.util.StatsEvent
import android.util.StatsLog
import com.android.internal.app.AssistUtils
import com.android.internal.logging.UiEventLogger
import com.android.systemui.assist.AssistLogger
import com.android.systemui.assist.PhoneStateMonitor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.settings.UserTracker
import com.google.android.systemui.assist.uihints.AssistantPresenceHandler
import javax.inject.Inject

/** Assist logger that also reports whether the next-generation assistant was invoked. */
@SysUISingleton
class GoogleAssistLogger
@Inject
constructor(
    context: Context,
    uiEventLogger: UiEventLogger,
    assistUtils: AssistUtils,
    phoneStateMonitor: PhoneStateMonitor,
    userTracker: UserTracker,
    private val assistantPresenceHandler: AssistantPresenceHandler,
) : AssistLogger(context, uiEventLogger, assistUtils, phoneStateMonitor, userTracker) {

    override fun reportAssistantInvocationExtraData() {
        StatsLog.write(
            StatsEvent.newBuilder()
                .setAtomId(ASSISTANT_INVOCATION_EXTRA_DATA_ATOM_ID)
                .writeInt(getOrCreateInstanceId().id)
                .writeBoolean(assistantPresenceHandler.isNgaAssistant)
                .build()
        )
    }

    private companion object {
        // ??? Google-internal atom; AOSP has no constant for it.
        const val ASSISTANT_INVOCATION_EXTRA_DATA_ATOM_ID = 100045
    }
}
