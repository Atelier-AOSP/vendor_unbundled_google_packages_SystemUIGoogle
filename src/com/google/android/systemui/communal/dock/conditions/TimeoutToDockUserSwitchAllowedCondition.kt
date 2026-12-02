/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.os.UserManager
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Met while no user restriction forbids switching users. */
class TimeoutToDockUserSwitchAllowedCondition
@Inject
constructor(
    private val userManager: UserManager,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @Application private val coroutineScope: CoroutineScope,
) : Condition(coroutineScope) {

    private var job: Job? = null

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        job = coroutineScope.launch { updateCondition(!isUserSwitchRestricted()) }
    }

    override fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun isUserSwitchRestricted(): Boolean =
        withContext(backgroundDispatcher) {
            userManager.hasUserRestriction(UserManager.DISALLOW_USER_SWITCH)
        }
}
