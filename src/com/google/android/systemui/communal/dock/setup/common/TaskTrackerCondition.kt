/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.common

import android.app.ActivityManager.RunningTaskInfo
import android.content.ComponentName
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.condition.Condition
import com.android.systemui.shared.system.ActivityManagerWrapper
import com.android.systemui.shared.system.TaskStackChangeListener
import com.android.systemui.shared.system.TaskStackChangeListeners
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupModule
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineScope

/** Met unless the top task is one of the disallowed components. */
class TaskTrackerCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    @Named(DockSetupModule.DISALLOWED_COMPONENTS)
    private val disallowedComponents: Set<@JvmSuppressWildcards ComponentName?>,
    private val activityManager: ActivityManagerWrapper,
    private val taskStackChangeListeners: TaskStackChangeListeners,
) : Condition(scope, true), TaskStackChangeListener {

    private var topTask: RunningTaskInfo? = null

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        taskStackChangeListeners.registerTaskStackListener(this)
        updateCurrentTask(activityManager.runningTask)
    }

    override fun stop() {
        topTask = null
        taskStackChangeListeners.unregisterTaskStackListener(this)
    }

    override fun onTaskMovedToFront(taskInfo: RunningTaskInfo) {
        super.onTaskMovedToFront(taskInfo)
        updateCurrentTask(taskInfo)
    }

    override fun onTaskRemoved(taskId: Int) {
        if (topTask?.taskId != taskId) return
        updateCurrentTask(null)
    }

    private fun updateCurrentTask(taskInfo: RunningTaskInfo?) {
        topTask = taskInfo
        updateCondition(taskInfo == null || taskInfo.topActivity !in disallowedComponents)
    }
}
