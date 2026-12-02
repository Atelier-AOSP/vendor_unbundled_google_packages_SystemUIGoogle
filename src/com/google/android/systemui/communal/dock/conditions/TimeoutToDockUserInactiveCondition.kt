/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.WakefulnessLifecycle
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met while the device is asleep or going to sleep. */
class TimeoutToDockUserInactiveCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val _wakefulnessLifecycle: WakefulnessLifecycle,
) : Condition(scope) {

    private val _wakefulnessObserver =
        object : WakefulnessLifecycle.Observer {
            override fun onStartedGoingToSleep() {
                updateState()
            }

            override fun onStartedWakingUp() {
                updateState()
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        updateState()
        _wakefulnessLifecycle.addObserver(_wakefulnessObserver)
    }

    override fun stop() {
        _wakefulnessLifecycle.removeObserver(_wakefulnessObserver)
    }

    private fun updateState() {
        val wakefulness = _wakefulnessLifecycle.wakefulness
        updateCondition(
            wakefulness == WakefulnessLifecycle.WAKEFULNESS_ASLEEP ||
                wakefulness == WakefulnessLifecycle.WAKEFULNESS_GOING_TO_SLEEP
        )
    }
}
