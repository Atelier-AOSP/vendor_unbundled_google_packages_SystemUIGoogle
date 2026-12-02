/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

import android.app.ActivityManager
import android.app.ActivityTaskManager
import android.app.TaskStackListener
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.IWindowManager
import com.android.internal.policy.IKeyguardLockedStateListener
import com.android.systemui.minmode.MinModeManager
import com.android.systemui.minmode.MinModeManager.Companion.STATE_MINMODE_ACTIVE
import com.android.systemui.minmode.MinModeManager.Companion.STATE_MINMODE_ENABLED
import com.android.systemui.minmode.MinModeManager.Companion.STATE_NONE
import com.android.systemui.minmode.MinModeManager.MinModeEventListener
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.power.shared.model.WakefulnessState
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.headsup.HeadsUpManager
import com.android.systemui.statusbar.notification.headsup.OnHeadsUpChangedListener
import com.android.wm.shell.bubbles.Bubbles
import dagger.Lazy
import java.util.Optional
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Follows the minmode state written through [MinModeProvider]: starts the minmode activity when the
 * device goes to sleep, wakes the device when it comes to the front, and locks the device while it
 * is on top.
 */
class MinModeObserver(
    private val context: Context,
    private val powerInteractor: PowerInteractor,
    private val coroutineScope: CoroutineScope,
    private val minModeStateDataSource: MinModeStateDataSource,
    private val activityTaskManager: ActivityTaskManager,
    private val powerManager: PowerManager,
    private val windowManager: IWindowManager,
    private val shadeInteractor: Lazy<ShadeInteractor>,
    private val headsUpManager: Lazy<HeadsUpManager>,
    private val bubbles: Optional<Bubbles>,
) : IKeyguardLockedStateListener.Stub(), MinModeManager {

    private data class MinModeActivityData(
        val name: String,
        val shouldGoHomeWhenLeavingMinMode: Boolean,
    )

    private val clients = mutableListOf<MinModeEventListener>()
    private val minModeTransitioning = MutableStateFlow(false)
    private var canSetMinModeActiveSetting = true
    private var minModeState = MinModeState()
    private var startMinModeFromKeyguard = false
    private var wasMainOrMinModeActivityOnTop = false
    private var finalDeviceLockJob: Job? = null
    private var shadeCollapsedJob: Job? = null
    private var startMinModeJob: Job? = null
    private var wakefulnessStateJob: Job? = null

    private val taskStackListener =
        object : TaskStackListener() {
            override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
                val className = taskInfo.topActivity?.className ?: return
                if (wasMainOrMinModeActivityOnTop) {
                    onMinModeActivityInForeground(className)
                }
            }

            override fun onTaskStackChanged() {
                val name = currentForegroundActivity?.name ?: return
                if (!wasMainOrMinModeActivityOnTop) {
                    onMinModeActivityInForeground(name)
                }
                setMinModeActiveSetting(
                    name == minModeState.minModeActivity && canSetMinModeActiveSetting
                )
                if (name == minModeState.minModeActivity) {
                    lockIfMinModeOnTop()
                } else if (finalDeviceLockJob?.isActive == true) {
                    finalDeviceLockJob?.cancel()
                }
            }
        }

    /**
     * The top visible activity. It should go home when leaving minmode if the main activity is
     * floating (in a bubble or a freeform window) in one of the top tasks.
     */
    private val currentForegroundActivity: MinModeActivityData?
        get() {
            val tasks = activityTaskManager.getTasks(MAX_TASKS) ?: return null
            var mainActivityIsFloating = false
            for (task in tasks) {
                val isAppBubbleTask = bubbles.map { it.isAppBubbleTask(task) }.orElse(false)
                val isFloating =
                    task.positionInParent.let { it != null && it.x != 0 && it.y != 0 } ||
                        isAppBubbleTask
                if (task.topActivity?.className == minModeState.mainActivity && isFloating) {
                    mainActivityIsFloating = true
                    break
                }
            }
            val name =
                activityTaskManager
                    .getTasks(1, /* filterOnlyVisibleRecents= */ true)
                    ?.firstOrNull()
                    ?.topActivity
                    ?.className ?: return null
            return MinModeActivityData(name, mainActivityIsFloating)
        }

    init {
        coroutineScope.launch {
            minModeStateDataSource.minModeStateFlow.collect { onMinModeStateChanged(it) }
        }
    }

    override fun addListener(callback: MinModeEventListener) {
        if (!clients.contains(callback)) {
            clients.add(callback)
        }
    }

    override fun removeListener(callback: MinModeEventListener) {
        clients.remove(callback)
    }

    override fun isMinModeEnabled(): Boolean =
        minModeState.minModeOn &&
            minModeState.minModeActivity.isNotEmpty() &&
            minModeState.minModePackage.isNotEmpty() &&
            minModeState.mainActivity.isNotEmpty() &&
            minModeState.mainPackage.isNotEmpty()

    override val isMinModeInForegroundFlow: Flow<Boolean>
        get() = minModeTransitioning

    override fun onKeyguardLockedStateChanged(isKeyguardLocked: Boolean) {
        if (isKeyguardLocked && startMinModeFromKeyguard) {
            startMinModeFromKeyguard = false
            Log.d(TAG, "Launching MinMode activity from keyguard")
            launchMinModeActivity()
        }
    }

    private fun onMinModeStateChanged(state: MinModeState) {
        if (minModeState.minModeOn && !minModeState.minModeForceExit && state.minModeForceExit) {
            Log.d(TAG, "Going to sleep due to minmode force exit")
            powerManager.goToSleep(SystemClock.uptimeMillis())
        }
        Log.d(TAG, "Setting minModeState to $state")
        powerManager.suppressAmbientDisplay(SUPPRESS_AMBIENT_DISPLAY_TOKEN, state.minModeOn)
        val wasMinModeOn = minModeState.minModeOn
        minModeState = state
        if (wasMinModeOn != state.minModeOn) {
            if (minModeState.minModeOn) {
                activityTaskManager.registerTaskStackListener(taskStackListener)
            } else {
                activityTaskManager.unregisterTaskStackListener(taskStackListener)
            }
            if (minModeState.minModeOn) {
                windowManager.addKeyguardLockedStateListener(this)
            } else {
                windowManager.removeKeyguardLockedStateListener(this)
            }
            collectWakefulnessState()
            updateShadeStateSubscription()
        }
        if (!state.minModeOn && wasMinModeOn) {
            minModeTransitioning.value = false
        }
        if (!state.minModeOn) {
            setMinModeActiveSetting(false)
        }
        val event =
            when {
                !isMinModeEnabled() -> STATE_NONE
                currentForegroundActivity?.name == minModeState.minModeActivity ->
                    STATE_MINMODE_ACTIVE
                else -> STATE_MINMODE_ENABLED
            }
        for (client in clients) {
            try {
                client.onEvent(event)
            } catch (e: Exception) {
                Log.e(TAG, "Error notifying listener $client", e)
            }
        }
    }

    private fun collectWakefulnessState() {
        if (wakefulnessStateJob?.isActive == true) {
            wakefulnessStateJob?.cancel()
        }
        if (!minModeState.minModeOn) return
        wakefulnessStateJob = coroutineScope.launch {
            powerInteractor.detailedWakefulness.collect {
                when (it.internalWakefulnessState) {
                    WakefulnessState.ASLEEP -> if (minModeState.minModeOn) lockIfNeeded()
                    WakefulnessState.AWAKE -> {
                        delay(MINMODE_TRANSITION_END_DELAY_MS)
                        minModeTransitioning.value = false
                    }
                    WakefulnessState.STARTING_TO_SLEEP ->
                        if (minModeState.minModeOn) onStartingToSleep()
                    else -> {}
                }
            }
        }
    }

    private fun onStartingToSleep() {
        val activity = currentForegroundActivity
        if (
            activity?.shouldGoHomeWhenLeavingMinMode == false ||
                activity?.name != minModeState.minModeActivity
        ) {
            minModeTransitioning.value = true
        }
        Log.d(TAG, "MinMode is starting")
        val foregroundActivity = currentForegroundActivity
        if (foregroundActivity == null) {
            Log.w(TAG, "No processes in ActivityManager. Skipping.")
            minModeTransitioning.value = false
            return
        }
        val name = foregroundActivity.name
        if (startMinModeJob?.isActive == true || startMinModeFromKeyguard) {
            Log.d(TAG, "Previous job is active. Skipping.")
            startMinModeJob?.cancel()
            minModeTransitioning.value = false
            startMinModeFromKeyguard = false
            return
        }
        val isMinModeOnTop = name == minModeState.minModeActivity
        val isMainOnTop = name == minModeState.mainActivity
        val isKeyguardLocked = windowManager.isKeyguardLocked
        val shouldGoHome = foregroundActivity.shouldGoHomeWhenLeavingMinMode && isMinModeOnTop
        wasMainOrMinModeActivityOnTop = isMainOnTop || isMinModeOnTop
        if (shouldGoHome) {
            powerInteractor.wakeUpForFullScreenIntent()
            context.startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            minModeTransitioning.value = false
        } else if (!isKeyguardLocked) {
            startMinModeFromKeyguard = true
        } else {
            startMinMode(isMinModeOnTop)
        }
    }

    private fun startMinMode(isMinModeOnTop: Boolean) {
        startMinModeJob = coroutineScope.launch {
            if (isMinModeOnTop) {
                delay(LAUNCH_DELAY_MS)
                launchActivity(minModeState.mainPackage, minModeState.mainActivity, null)
            } else {
                delay(LAUNCH_DELAY_MS)
                launchMinModeActivity()
            }
        }
    }

    private fun launchMinModeActivity() {
        launchActivity(
            minModeState.minModePackage,
            minModeState.minModeActivity,
            ACTION_START_MINMODE,
        )
    }

    private fun launchActivity(packageName: String, className: String, action: String?) {
        try {
            val intent =
                Intent(action)
                    .setComponent(ComponentName(packageName, className))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch activity", e)
            minModeTransitioning.value = false
        }
    }

    private fun onMinModeActivityInForeground(name: String) {
        if (
            name == minModeState.minModeActivity ||
                (name == minModeState.mainActivity && windowManager.isKeyguardLocked)
        ) {
            Log.d(TAG, "Wake up. Top activity: $name")
            powerInteractor.wakeUpForFullScreenIntent()
        }
    }

    private fun lockIfMinModeOnTop() {
        if (finalDeviceLockJob?.isActive == true) {
            finalDeviceLockJob?.cancel()
        }
        finalDeviceLockJob = coroutineScope.launch {
            delay(LOCK_DELAY_MS)
            if (currentForegroundActivity?.name == minModeState.minModeActivity) {
                lockIfNeeded()
            }
        }
    }

    private fun lockIfNeeded() {
        if (windowManager.isKeyguardLocked) return
        Log.d(TAG, "Device is unlocked. Locking now...")
        try {
            windowManager.lockNow(null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to lock the device", e)
        }
    }

    private fun updateShadeStateSubscription() {
        if (shadeCollapsedJob?.isActive == true) {
            shadeCollapsedJob?.cancel()
        }
        if (!minModeState.minModeOn) return
        shadeCollapsedJob = coroutineScope.launch {
            combine(
                    shadeInteractor.get().isQsExpanded,
                    shadeInteractor.get().isShadeFullyCollapsed,
                    onHeadsUpChangedFlow(),
                ) { isQsExpanded, isShadeFullyCollapsed, hasPinnedHeadsUp ->
                    !isQsExpanded && isShadeFullyCollapsed && !hasPinnedHeadsUp
                }
                .distinctUntilChanged()
                .collect { canSet ->
                    canSetMinModeActiveSetting = canSet
                    setMinModeActiveSetting(
                        currentForegroundActivity?.name == minModeState.minModeActivity && canSet
                    )
                }
        }
    }

    private fun onHeadsUpChangedFlow(): Flow<Boolean> = callbackFlow {
        trySend(headsUpManager.get().hasPinnedHeadsUp())
        val listener =
            object : OnHeadsUpChangedListener {
                override fun onHeadsUpPinned(entry: NotificationEntry) {
                    trySend(true)
                }

                override fun onHeadsUpUnPinned(entry: NotificationEntry) {
                    trySend(false)
                }
            }
        headsUpManager.get().addListener(listener)
        awaitClose { headsUpManager.get().removeListener(listener) }
    }

    private fun setMinModeActiveSetting(active: Boolean) {
        Log.d(TAG, "setMinModeActiveSetting: $active")
        Settings.Global.putInt(
            context.contentResolver,
            Settings.Global.MINMODE_ACTIVE,
            if (active) 1 else 0,
        )
    }

    private companion object {
        const val TAG = "MinModeObserver"
        const val ACTION_START_MINMODE = "com.android.systemui.action.START_MINMODE"
        const val SUPPRESS_AMBIENT_DISPLAY_TOKEN = "MinModeObserver:SuppressAmbientDisplay"
        const val MAX_TASKS = 3
        const val LAUNCH_DELAY_MS = 100L
        const val LOCK_DELAY_MS = 400L
        const val MINMODE_TRANSITION_END_DELAY_MS = 200L
    }
}
