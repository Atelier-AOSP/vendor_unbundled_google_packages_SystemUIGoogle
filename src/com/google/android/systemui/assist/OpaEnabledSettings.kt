/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist

import android.content.Context
import android.os.UserHandle
import com.android.internal.app.AssistUtils
import com.android.systemui.util.Assert
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpaEnabledSettings @Inject constructor(private val context: Context) {
    fun isAgsaAssistant(): Boolean {
        Assert.isNotMainThread()
        return AssistUtils(context)
            .getAssistComponentForUser(UserHandle.USER_CURRENT)
            ?.flattenToString() == GSA_VOICE_INTERACTION_SERVICE
    }

    private companion object {
        const val GSA_VOICE_INTERACTION_SERVICE =
            "com.google.android.googlequicksearchbox/" +
                "com.google.android.voiceinteraction.GsaVoiceInteractionService"
    }
}
