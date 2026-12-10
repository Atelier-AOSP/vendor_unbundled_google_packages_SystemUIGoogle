/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.setup

import android.content.Context
import android.content.IntentFilter
import com.android.systemui.CoreStartable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class SetupWizardStartable
@Inject
constructor(
    private val broadcastDispatcher: BroadcastDispatcher,
    private val setupReceiver: SetupReceiver,
) : CoreStartable {
    override fun start() {
        broadcastDispatcher.registerReceiver(
            setupReceiver,
            IntentFilter(ACTION_PLATFORM_SWITCH),
            flags = Context.RECEIVER_EXPORTED,
        )
    }
}
