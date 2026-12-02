/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.tips.domain.interactor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.view.MotionEvent
import com.android.internal.logging.UiEventLogger
import com.android.systemui.CoreStartable
import com.android.systemui.assist.AssistManager
import com.android.systemui.assist.domain.interactor.AssistInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.globalactions.domain.interactor.GlobalActionsInteractor
import com.android.systemui.shared.system.TaskStackChangeListener
import com.android.systemui.shared.system.TaskStackChangeListeners
import com.android.systemui.statusbar.gesture.TapGestureDetector
import com.android.systemui.util.time.SystemClock
import com.google.android.systemui.tips.data.model.HistoricalTipsModel
import com.google.android.systemui.tips.data.model.TipType
import com.google.android.systemui.tips.data.repository.ContextualTipsRepository
import com.google.android.systemui.tips.data.repository.ContextualTipsRepository.Companion.KEY_INITIALIZATION_TIMESTAMP
import com.google.android.systemui.tips.data.repository.ContextualTipsRepository.Companion.KEY_PRECONDITION_CHECK_TIMESTAMP
import com.google.android.systemui.tips.data.repository.ContextualTipsRepository.Companion.LONG_PRESS_POWER_ASSISTANT
import com.google.android.systemui.tips.data.repository.SetupWizardRepository
import javax.inject.Inject
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Sends Pixel Tips contextual tips: how to take a screenshot for users coming from iOS, and how to
 * power off for users coming from non-Pixel devices, when the power button long press opens the
 * assistant and the user keeps dismissing the power menu or the assistant.
 */
@SysUISingleton
class ContextualTipsInteractor
@Inject
constructor(
    @Application private val applicationContext: Context,
    @Application private val applicationScope: CoroutineScope,
    @Main private val mainDispatcher: CoroutineDispatcher,
    private val repository: ContextualTipsRepository,
    private val setupWizardRepository: SetupWizardRepository,
    private val globalActionsInteractor: GlobalActionsInteractor,
    private val assistInteractor: AssistInteractor,
    private val tapGestureDetector: TapGestureDetector,
    private val systemClock: SystemClock,
    private val logger: UiEventLogger,
) : CoreStartable {
    private val _eligibleForPowerOffTip = MutableStateFlow(false)
    val eligibleForPowerOffTip: StateFlow<Boolean> = _eligibleForPowerOffTip.asStateFlow()

    private val _eligibleForScreenshotTip = MutableStateFlow(false)
    val eligibleForScreenshotTip: StateFlow<Boolean> = _eligibleForScreenshotTip.asStateFlow()

    private val _isOver30Days = MutableStateFlow(false)
    val isOver30Days: StateFlow<Boolean> = _isOver30Days.asStateFlow()

    private val _priorDeviceType = MutableStateFlow(DEVICE_TYPE_UNKNOWN)
    val priorDeviceType: StateFlow<String> = _priorDeviceType.asStateFlow()

    private var isListeningTaskStack = false
    private var lastAssistantTaskId = 0
    private var lastTopPackage = UNKNOWN
    private var lastTopActivity = UNKNOWN

    private var removeTaskStackListenerJob: Job? = null
    private var removeTapGestureCallbackJob: Job? = null
    private var resetAssistantStartCountJob: Job? = null
    private var resetAssistantDismissCountJob: Job? = null
    private var resetPowerMenuDismissCountJob: Job? = null

    private val taskListener =
        object : TaskStackChangeListener {
            override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
                val topPackage = taskInfo.topActivity?.packageName ?: UNKNOWN
                val topActivity = taskInfo.topActivity?.className ?: UNKNOWN
                if (
                    topPackage == GSA_PACKAGE && topActivity.startsWith(ASSISTANT_ACTIVITY_PREFIX)
                ) {
                    if (taskInfo.taskId <= lastAssistantTaskId) return
                    lastAssistantTaskId = taskInfo.taskId
                }
                if (
                    lastTopPackage == GSA_PACKAGE &&
                        topPackage != GSA_PACKAGE &&
                        lastTopActivity.startsWith(ASSISTANT_ACTIVITY_PREFIX) &&
                        !topActivity.startsWith(ASSISTANT_ACTIVITY_PREFIX)
                ) {
                    repository._assistantDismissals.update { it + 1 }
                }
                lastTopPackage = topPackage
                lastTopActivity = topActivity
            }
        }

    override fun start() {
        if (applicationContext.packageManager?.hasSystemFeature(FEATURE_PIXEL_2024) != true) {
            return
        }

        val initializationTimestamp =
            repository.preferences.getLong(KEY_INITIALIZATION_TIMESTAMP, 0)
        val over30Days = isOver30Days(initializationTimestamp)
        if (over30Days) {
            logger.log(LogEvent.CONTEXTUAL_TIPS_OVER_30_DAYS)
        }
        _isOver30Days.value = over30Days
        if (initializationTimestamp == 0L) {
            repository.preferences
                .edit()
                .putLong(KEY_INITIALIZATION_TIMESTAMP, systemClock.currentTimeMillis())
                .apply()
            logger.log(LogEvent.CONTEXTUAL_TIPS_INITED)
        }
        repository.preferences.edit().putLong(KEY_PRECONDITION_CHECK_TIMESTAMP, 0).apply()

        followDeviceOriginChanges()
        applicationScope.launch {
            combine(isOver30Days, repository.longPressOnPowerBehavior) { over30, behavior ->
                    !over30 && behavior == LONG_PRESS_POWER_ASSISTANT
                }
                .distinctUntilChanged()
                .flatMapLatest { if (it) globalActionsInteractor.isVisible else emptyFlow() }
                .filter { it }
                .collect { repository._powerMenuStartCount.update { it + 1 } }
        }
        setupScreenshotTipTrigger()
        setupPowerOffTipTrigger()
    }

    private fun followDeviceOriginChanges() {
        applicationScope.launch {
            setupWizardRepository.isWipedOut
                .filter { it }
                .distinctUntilChanged()
                .collect {
                    // A wiped out device is treated like one set up over 30 days ago: no tips.
                    _isOver30Days.value = true
                    logger.log(LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_WIPED_OUT)
                }
        }
        applicationScope.launch {
            isOver30Days
                .filter { it }
                .distinctUntilChanged()
                .collect { logger.log(LogEvent.CONTEXTUAL_TIPS_OVER_30_DAYS) }
        }
        applicationScope.launch {
            combine(
                    setupWizardRepository.sourceDeviceType,
                    setupWizardRepository.sourceDeviceName,
                    isOver30Days,
                ) { type, name, over30Days ->
                    when {
                        // Stock keys this off isOver30Days, which a wipe-out also sets.
                        over30Days -> DEVICE_TYPE_WIPED_OUT
                        type == DEVICE_TYPE_ANDROID && name.startsWith(PIXEL, ignoreCase = true) ->
                            DEVICE_TYPE_PIXEL
                        else -> type
                    }
                }
                .distinctUntilChanged()
                .collect { type ->
                    _priorDeviceType.value = type
                    logger.log(
                        when (type) {
                            DEVICE_TYPE_ANDROID -> LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_ANDROID
                            DEVICE_TYPE_IOS -> LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_IOS
                            DEVICE_TYPE_PIXEL -> LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_PIXEL
                            DEVICE_TYPE_WIPED_OUT ->
                                LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_WIPED_OUT
                            else -> LogEvent.CONTEXTUAL_TIPS_SOURCE_DEVICE_UNKNOWN
                        }
                    )
                }
        }
    }

    private fun setupScreenshotTipTrigger() {
        applicationScope.launch {
            combine(isOver30Days, priorDeviceType, repository.longPressOnPowerBehavior) {
                    over30,
                    deviceType,
                    behavior ->
                    !over30 &&
                        deviceType == DEVICE_TYPE_IOS &&
                        behavior == LONG_PRESS_POWER_ASSISTANT
                }
                .distinctUntilChanged()
                .collect { _eligibleForScreenshotTip.value = it }
        }
        applicationScope.launch {
            eligibleForScreenshotTip
                .flatMapLatest { eligible ->
                    if (eligible) {
                        logger.log(LogEvent.CONTEXTUAL_SCREENSHOT_TIP_ELIGIBLE)
                        repository.powerMenuDismissCount
                    } else {
                        emptyFlow()
                    }
                }
                .collect { onPowerMenuDismissCountChange(it) }
        }
        applicationScope.launch {
            eligibleForScreenshotTip
                .flatMapLatest { if (it) globalActionsInteractor.isVisible else emptyFlow() }
                .collect { visible ->
                    if (!visible) repository._powerMenuDismissCount.update { it + 1 }
                }
        }
        applicationScope.launch {
            repository.powerMenuStartCount.filter { it > 0 }.collect { refreshPreconditions() }
        }
    }

    private fun setupPowerOffTipTrigger() {
        applicationScope.launch {
            combine(isOver30Days, priorDeviceType, repository.longPressOnPowerBehavior) {
                    over30,
                    deviceType,
                    behavior ->
                    !over30 &&
                        deviceType != DEVICE_TYPE_PIXEL &&
                        behavior == LONG_PRESS_POWER_ASSISTANT
                }
                .distinctUntilChanged()
                .collect { _eligibleForPowerOffTip.value = it }
        }
        applicationScope.launch {
            eligibleForPowerOffTip
                .flatMapLatest { eligible ->
                    if (eligible) {
                        logger.log(LogEvent.CONTEXTUAL_POWER_OFF_TIP_ELIGIBLE)
                        combine(
                            repository.assistantDismissals,
                            repository.approxAssistantDismissals,
                        ) { dismissals, approxDismissals ->
                            maxOf(dismissals, approxDismissals)
                        }
                    } else {
                        emptyFlow()
                    }
                }
                .distinctUntilChanged()
                .collect { onAssistantDismissCountChange(it) }
        }
        applicationScope.launch {
            eligibleForPowerOffTip
                .flatMapLatest { if (it) assistInteractor.latestInvocationType else emptyFlow() }
                .filter { it == AssistManager.INVOCATION_TYPE_POWER_BUTTON_LONG_PRESS }
                .collect { listenAssistantDismiss() }
        }
        applicationScope.launch {
            eligibleForPowerOffTip
                .flatMapLatest { if (it) globalActionsInteractor.isVisible else emptyFlow() }
                .filter { it }
                .collect { dismissOnScreenTip() }
        }
        applicationScope.launch {
            repository.assistantStartCount.filter { it > 0 }.collect { refreshPreconditions() }
        }
    }

    /** Watches how the assistant opened by the power button gets dismissed. */
    private fun listenAssistantDismiss() {
        repository._assistantStartCount.update { it + 1 }
        if (!isListeningTaskStack) {
            TaskStackChangeListeners.getInstance().registerTaskStackListener(taskListener)
            isListeningTaskStack = true
        }
        removeTaskStackListenerJob?.cancel()
        removeTaskStackListenerJob =
            applicationScope.launch(mainDispatcher) {
                delay(ASSISTANT_DISMISS_TIMEOUT)
                TaskStackChangeListeners.getInstance().unregisterTaskStackListener(taskListener)
                lastTopPackage = UNKNOWN
                lastTopActivity = UNKNOWN
                isListeningTaskStack = false
            }

        tapGestureDetector.addOnGestureDetectedCallback(TAG, ::onTap)
        removeTapGestureCallbackJob?.cancel()
        removeTapGestureCallbackJob =
            applicationScope.launch(mainDispatcher) {
                delay(ASSISTANT_DISMISS_TIMEOUT)
                tapGestureDetector.removeOnGestureDetectedCallback(TAG)
            }

        resetAssistantStartCountJob?.cancel()
        resetAssistantStartCountJob =
            applicationScope.launch(mainDispatcher) {
                delay(ASSISTANT_START_COUNT_TIMEOUT)
                repository._assistantStartCount.value = 0
            }
    }

    private fun onTap(event: MotionEvent) {
        val displayMetrics = applicationContext.resources.displayMetrics
        if (
            isAssistantDismiss(
                event.x,
                event.y,
                displayMetrics.widthPixels,
                displayMetrics.heightPixels,
            )
        ) {
            repository._approxAssistantDismissals.update { it + 1 }
            removeTapGestureCallbackJob?.cancel()
            tapGestureDetector.removeOnGestureDetectedCallback(TAG)
        }
    }

    /** Whether a tap at ([x], [y]) is outside the assistant UI at the bottom of the screen. */
    private fun isAssistantDismiss(x: Float, y: Float, width: Int, height: Int): Boolean {
        if (height > width) {
            return y <= height * 0.5
        }
        return y <= height * 0.15 || x < width * 0.2 || x > width * 0.8
    }

    private fun onAssistantDismissCountChange(count: Int) {
        if (count > 0 && count % 2 == 0) {
            applicationScope.launch(mainDispatcher) {
                delay(SHOW_TIP_DELAY)
                showTip(TipType.POWER_OFF)
            }
            repository._approxAssistantDismissals.value = 0
            repository._assistantDismissals.value = 0
        }
        if (count > 0) {
            resetAssistantDismissCountJob?.cancel()
            resetAssistantDismissCountJob =
                applicationScope.launch(mainDispatcher) {
                    delay(DISMISS_COUNT_TIMEOUT)
                    repository._approxAssistantDismissals.value = 0
                    repository._assistantDismissals.value = 0
                }
        }
    }

    private fun onPowerMenuDismissCountChange(count: Int) {
        if (count > 0 && count % 2 == 0) {
            applicationScope.launch(mainDispatcher) {
                delay(SHOW_TIP_DELAY)
                showTip(TipType.SCREENSHOT)
            }
            repository._powerMenuDismissCount.value = 0
        }
        if (count > 0) {
            resetPowerMenuDismissCountJob?.cancel()
            resetPowerMenuDismissCountJob =
                applicationScope.launch(mainDispatcher) {
                    delay(DISMISS_COUNT_TIMEOUT)
                    repository._powerMenuDismissCount.value = 0
                }
        }
    }

    /** Hides a tip shown over the assistant once the power menu opens. */
    private fun dismissOnScreenTip() {
        if (repository.assistantStartCount.value <= 0) return
        val intent = Intent(ACTION_DISMISS_ON_SCREEN).setPackage(TIPS_PACKAGE)
        try {
            applicationContext.sendBroadcast(intent, PERMISSION_RECEIVE_DISMISS_SIGNAL)
        } catch (e: Exception) {
            // ??? R8 stripped a log of the exception here.
        }
    }

    /** Re-reads the Setup Wizard state at most once a day. */
    private suspend fun refreshPreconditions() {
        val lastCheck = repository.preferences.getLong(KEY_PRECONDITION_CHECK_TIMESTAMP, 0)
        if (lastCheck >= systemClock.currentTimeMillis() - 1.days.inWholeMilliseconds) return

        val over30Days =
            isOver30Days(repository.preferences.getLong(KEY_INITIALIZATION_TIMESTAMP, 0))
        if (!over30Days) {
            setupWizardRepository.refresh()
        }
        _isOver30Days.value = over30Days
        repository.preferences
            .edit()
            .putLong(KEY_PRECONDITION_CHECK_TIMESTAMP, systemClock.currentTimeMillis())
            .apply()
    }

    private fun isOver30Days(initializationTimestamp: Long) =
        initializationTimestamp > 0 &&
            initializationTimestamp < systemClock.currentTimeMillis() - 30.days.inWholeMilliseconds

    private fun showTip(type: TipType) {
        val now = systemClock.currentTimeMillis()
        val (action, sentEvent, allowed) =
            when (type) {
                TipType.SCREENSHOT -> {
                    logger.log(LogEvent.CONTEXTUAL_SCREENSHOT_TIP_TRIGGERED)
                    Triple(
                        ACTION_LAUNCH_SCREENSHOT_TIP,
                        LogEvent.CONTEXTUAL_SCREENSHOT_TIP_SENT,
                        canShowTip(repository.screenshotTipHistory.value, now),
                    )
                }
                TipType.POWER_OFF -> {
                    logger.log(LogEvent.CONTEXTUAL_POWER_OFF_TIP_TRIGGERED)
                    Triple(
                        ACTION_LAUNCH_POWER_OFF_TIP,
                        LogEvent.CONTEXTUAL_POWER_OFF_TIP_SENT,
                        canShowTip(repository.powerOffTipHistory.value, now),
                    )
                }
                else -> return
            }
        // At most one tip of each kind in the last day: skip when both were sent.
        val tipsSentToday =
            listOf(
                    repository.screenshotTipHistory.value.lastTimestamp,
                    repository.powerOffTipHistory.value.lastTimestamp,
                )
                .count { it > systemClock.currentTimeMillis() - 1.days.inWholeMilliseconds }
        if (!allowed || tipsSentToday >= 2) return

        val intent =
            Intent()
                .setAction(action)
                .setPackage(TIPS_PACKAGE)
                .setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
                )
        try {
            applicationContext.startActivity(intent)
            repository.updateTriggeringHistory(type)
            logger.log(sentEvent)
        } catch (e: Exception) {
            // ??? R8 stripped a log of the exception here.
        }
    }

    /** At most three times, not twice within a week and not twice within a day. */
    private fun canShowTip(history: HistoricalTipsModel, now: Long) =
        history.lastTimestamp < now - 1.days.inWholeMilliseconds &&
            history.penultimateTimestamp < now - 7.days.inWholeMilliseconds &&
            history.count <= 2

    enum class LogEvent(private val id: Int) : UiEventLogger.UiEventEnum {
        CONTEXTUAL_TIPS_INITED(1705),
        CONTEXTUAL_TIPS_OVER_30_DAYS(1711),
        CONTEXTUAL_TIPS_SOURCE_DEVICE_UNKNOWN(1701),
        CONTEXTUAL_TIPS_SOURCE_DEVICE_ANDROID(1702),
        CONTEXTUAL_TIPS_SOURCE_DEVICE_PIXEL(2016),
        CONTEXTUAL_TIPS_SOURCE_DEVICE_IOS(1703),
        CONTEXTUAL_TIPS_SOURCE_DEVICE_WIPED_OUT(1704),
        CONTEXTUAL_SCREENSHOT_TIP_ELIGIBLE(1687),
        CONTEXTUAL_SCREENSHOT_TIP_TRIGGERED(1685),
        CONTEXTUAL_SCREENSHOT_TIP_SENT(1678),
        CONTEXTUAL_POWER_OFF_TIP_ELIGIBLE(1688),
        CONTEXTUAL_POWER_OFF_TIP_TRIGGERED(1686),
        CONTEXTUAL_POWER_OFF_TIP_SENT(1679),
        CONTEXTUAL_MUTE_VOLUME_TIP_ELIGIBLE(1795),
        CONTEXTUAL_MUTE_VOLUME_TIP_TRIGGERED(1796),
        CONTEXTUAL_MUTE_VOLUME_TIP_SENT(1797);

        override fun getId() = id
    }

    private companion object {
        const val TAG = "ContextualTipsInteractor"
        const val FEATURE_PIXEL_2024 = "com.google.android.feature.PIXEL_2024_EXPERIENCE"
        const val UNKNOWN = "unknown"
        const val PIXEL = "Pixel"

        const val DEVICE_TYPE_UNKNOWN = "unknown"
        const val DEVICE_TYPE_ANDROID = "android"
        const val DEVICE_TYPE_IOS = "ios"
        const val DEVICE_TYPE_PIXEL = "pixel"
        const val DEVICE_TYPE_WIPED_OUT = "wiped_out"

        const val GSA_PACKAGE = "com.google.android.googlequicksearchbox"
        const val ASSISTANT_ACTIVITY_PREFIX = "com.google.android.apps.search.assistant."

        const val TIPS_PACKAGE = "com.google.android.apps.tips"
        const val ACTION_DISMISS_ON_SCREEN =
            "com.google.android.apps.tips.contextual.triggering.DISMISS_ON_SCREEN"
        const val ACTION_LAUNCH_SCREENSHOT_TIP =
            "com.google.android.apps.tips.contextual.triggering.LAUNCH_ON_SCREEN_TAKE_SCREENSHOT"
        const val ACTION_LAUNCH_POWER_OFF_TIP =
            "com.google.android.apps.tips.contextual.triggering.LAUNCH_ON_SCREEN_POWER_OFF"
        const val PERMISSION_RECEIVE_DISMISS_SIGNAL =
            "com.google.android.systemui.permission.RECEIVE_CONTEXTUAL_UI_DISMISS_SIGNAL"

        val ASSISTANT_DISMISS_TIMEOUT = 5.seconds
        val ASSISTANT_START_COUNT_TIMEOUT = 20.seconds
        val SHOW_TIP_DELAY = 500.milliseconds
        val DISMISS_COUNT_TIMEOUT = 10.seconds
    }
}
