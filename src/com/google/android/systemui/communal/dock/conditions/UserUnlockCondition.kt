/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met while the current user is unlocked. */
class UserUnlockCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val context: Context,
    private val userManager: UserManager,
) : Condition(scope) {

    private val intentFilter = IntentFilter(Intent.ACTION_USER_UNLOCKED)

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                update()
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        context.registerReceiver(receiver, intentFilter, Context.RECEIVER_EXPORTED)
        update()
    }

    override fun stop() {
        context.unregisterReceiver(receiver)
    }

    private fun update() {
        updateCondition(userManager.isUserUnlocked)
    }
}
