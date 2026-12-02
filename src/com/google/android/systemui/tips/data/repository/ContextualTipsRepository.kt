/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.tips.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.util.settings.GlobalSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.android.systemui.util.time.SystemClock
import com.google.android.systemui.tips.data.model.HistoricalTipsModel
import com.google.android.systemui.tips.data.model.TipType
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Counters and history the contextual tips triggers are based on. */
@SysUISingleton
class ContextualTipsRepository
@Inject
constructor(
    @Application context: Context,
    @Background backgroundDispatcher: CoroutineDispatcher,
    private val globalSettings: GlobalSettings,
    private val systemClock: SystemClock,
) {
    val _powerMenuStartCount = MutableStateFlow(0)
    val powerMenuStartCount: StateFlow<Int> = _powerMenuStartCount.asStateFlow()

    val _powerMenuDismissCount = MutableStateFlow(0)
    val powerMenuDismissCount: StateFlow<Int> = _powerMenuDismissCount.asStateFlow()

    val _assistantStartCount = MutableStateFlow(0)
    val assistantStartCount: StateFlow<Int> = _assistantStartCount.asStateFlow()

    /** Taps outside the assistant UI that likely dismissed it. */
    val _approxAssistantDismissals = MutableStateFlow(0)
    val approxAssistantDismissals: StateFlow<Int> = _approxAssistantDismissals.asStateFlow()

    /** Times the user left the assistant activity for another task. */
    val _assistantDismissals = MutableStateFlow(0)
    val assistantDismissals: StateFlow<Int> = _assistantDismissals.asStateFlow()

    val longPressOnPowerBehavior: Flow<Int> =
        globalSettings
            .observerFlow(Settings.Global.POWER_BUTTON_LONG_PRESS)
            .onStart { emit(Unit) }
            .map {
                globalSettings.getInt(
                    Settings.Global.POWER_BUTTON_LONG_PRESS,
                    LONG_PRESS_POWER_ASSISTANT,
                )
            }
            .flowOn(backgroundDispatcher)

    val preferences: SharedPreferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val _screenshotTipHistory =
        MutableStateFlow(readTipsHistoryFromPreferences(TipType.SCREENSHOT))
    val screenshotTipHistory: StateFlow<HistoricalTipsModel> = _screenshotTipHistory.asStateFlow()

    private val _powerOffTipHistory =
        MutableStateFlow(readTipsHistoryFromPreferences(TipType.POWER_OFF))
    val powerOffTipHistory: StateFlow<HistoricalTipsModel> = _powerOffTipHistory.asStateFlow()

    /** Records that a tip of [type] was just sent. */
    fun updateTriggeringHistory(type: TipType) {
        val history =
            when (type) {
                TipType.SCREENSHOT -> _screenshotTipHistory
                TipType.POWER_OFF -> _powerOffTipHistory
                else -> error("Unsupported type $type!")
            }
        val previous = history.value
        history.value =
            HistoricalTipsModel(
                lastTimestamp = systemClock.currentTimeMillis(),
                penultimateTimestamp = previous.lastTimestamp,
                count = previous.count + 1,
            )
        writeTipsHistoryToPreferences(type, history.value)
    }

    private fun readTipsHistoryFromPreferences(type: TipType): HistoricalTipsModel =
        when (type) {
            TipType.SCREENSHOT ->
                HistoricalTipsModel(
                    lastTimestamp = preferences.getLong(KEY_SCREENSHOT_LAST_TIMESTAMP, 0),
                    penultimateTimestamp =
                        preferences.getLong(KEY_SCREENSHOT_PENULTIMATE_TIMESTAMP, 0),
                    count = preferences.getInt(KEY_SCREENSHOT_COUNT, 0),
                )
            TipType.POWER_OFF ->
                HistoricalTipsModel(
                    lastTimestamp = preferences.getLong(KEY_POWER_OFF_LAST_TIMESTAMP, 0),
                    penultimateTimestamp =
                        preferences.getLong(KEY_POWER_OFF_PENULTIMATE_TIMESTAMP, 0),
                    count = preferences.getInt(KEY_POWER_OFF_COUNT, 0),
                )
            else -> HistoricalTipsModel(lastTimestamp = 0, penultimateTimestamp = 0, count = 0)
        }

    private fun writeTipsHistoryToPreferences(type: TipType, history: HistoricalTipsModel) {
        val editor = preferences.edit()
        when (type) {
            TipType.SCREENSHOT -> {
                editor.putLong(KEY_SCREENSHOT_LAST_TIMESTAMP, history.lastTimestamp)
                editor.putLong(KEY_SCREENSHOT_PENULTIMATE_TIMESTAMP, history.penultimateTimestamp)
                editor.putInt(KEY_SCREENSHOT_COUNT, history.count)
            }
            TipType.POWER_OFF -> {
                editor.putLong(KEY_POWER_OFF_LAST_TIMESTAMP, history.lastTimestamp)
                editor.putLong(KEY_POWER_OFF_PENULTIMATE_TIMESTAMP, history.penultimateTimestamp)
                editor.putInt(KEY_POWER_OFF_COUNT, history.count)
            }
            else -> error("Unsupported type $type!")
        }
        editor.apply()
    }

    companion object {
        /** PhoneWindowManager.LONG_PRESS_POWER_ASSISTANT. */
        const val LONG_PRESS_POWER_ASSISTANT = 5

        const val KEY_INITIALIZATION_TIMESTAMP = "initialization_timestamp"
        const val KEY_PRECONDITION_CHECK_TIMESTAMP = "precondition_check_timestamp"

        private const val PREFERENCES_NAME = "contextual_tips_preferences"
        private const val KEY_SCREENSHOT_LAST_TIMESTAMP = "screenshot_tip_last_timestamp"
        private const val KEY_SCREENSHOT_PENULTIMATE_TIMESTAMP =
            "screenshot_tip_penultimate_timestamp"
        private const val KEY_SCREENSHOT_COUNT = "screenshot_tip_count"
        private const val KEY_POWER_OFF_LAST_TIMESTAMP = "power_off_tip_last_timestamp"
        private const val KEY_POWER_OFF_PENULTIMATE_TIMESTAMP =
            "power_off_tip_penultimate_timestamp"
        private const val KEY_POWER_OFF_COUNT = "power_off_tip_count"
    }
}
