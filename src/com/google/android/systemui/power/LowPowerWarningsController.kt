/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import com.android.internal.logging.UiEventLogger
import com.android.systemui.power.BatteryWarningEvents.LowBatteryWarningEvent
import com.android.systemui.util.settings.GlobalSettings
import com.google.android.systemui.power.batteryevent.aidl.BatteryEventType
import com.google.android.systemui.res.R
import java.util.concurrent.Executor

class LowPowerWarningsController(
    val context: Context,
    val executor: Executor,
    val globalSettings: GlobalSettings,
    val uiEventLogger: UiEventLogger,
    val severeLowBatteryNotification: SevereLowBatteryNotification,
) {
    val lowBatteryNotification = LowBatteryNotification(context)
    val extremeLowNotification = ExtremeLowBatteryNotification(context, uiEventLogger)
    val powerManager: PowerManager? = context.getSystemService(PowerManager::class.java)

    @JvmField var prevBatteryEventTypes: List<BatteryEventType> = emptyList()
    @JvmField var prevBatteryLevel: Int? = null
    @JvmField var prevPowerSaveEnabledAsync: Boolean? = null

    @JvmField var lowBatterySectionEntered: Boolean = false
    @JvmField var lowBatteryNotificationCancelled: Boolean = false
    @JvmField var severeLowBatterySectionEntered: Boolean = false
    @JvmField var severeLowBatteryNotificationCancelled: Boolean = false
    @JvmField var extremeLowBatterySectionEntered: Boolean = false
    @JvmField var lowBatteryNotificationAlertedForSevereLowBattery: Boolean = false

    init {
        Settings.Secure.putInt(
            context.contentResolver,
            Settings.Secure.SUPPRESS_AUTO_BATTERY_SAVER_SUGGESTION,
            1,
        )
        Settings.Secure.putInt(
            context.contentResolver,
            Settings.Secure.LOW_POWER_WARNING_ACKNOWLEDGED,
            1,
        )
    }

    fun cancelNotification() {
        if (lowBatterySectionEntered) {
            Log.d(TAG, "cancelNotification->lowBatterySection")
            lowBatteryNotification.mNotificationManager.cancelAsUser(
                "low_battery",
                3,
                UserHandle.ALL,
            )
            lowBatteryNotificationCancelled = true
        }
        if (severeLowBatterySectionEntered) {
            Log.d(TAG, "cancelNotification->severeLowBatterySection")
            severeLowBatteryNotification.cancel()
            severeLowBatteryNotificationCancelled = true
        }
        if (extremeLowBatterySectionEntered) {
            Log.d(TAG, "cancelNotification->extremeLowBatterySection")
            extremeLowNotification.mNotificationManager.cancelAsUser(
                "low_battery",
                R.string.extreme_low_battery_notification_title,
                UserHandle.ALL,
            )
        }
    }

    fun isScheduledByPercentage(): Boolean {
        return globalSettings.getInt("automatic_power_save_mode", 0) == 0 &&
            globalSettings.getInt("low_power_trigger_level", 0) > 0
    }

    fun onBatteryEventUpdate(batteryLevel: Int, eventList: List<BatteryEventType>) {
        prevBatteryLevel = batteryLevel
        prevBatteryEventTypes = eventList

        if (
            (lowBatterySectionEntered ||
                lowBatteryNotificationCancelled ||
                severeLowBatterySectionEntered ||
                severeLowBatteryNotificationCancelled) && batteryLevel >= 30
        ) {
            // Stock's message lacks the ", " before severeLowBatteryNotificationCancelled.
            Log.d(
                TAG,
                "reset section guard for low/severe low. batteryLevel:$batteryLevel" +
                    " | lowBatterySectionEntered:$lowBatterySectionEntered -> false," +
                    " lowBatteryNotificationCancelled:$lowBatteryNotificationCancelled -> false," +
                    " severeLowBatterySectionEntered:$severeLowBatterySectionEntered -> false" +
                    "severeLowBatteryNotificationCancelled:$severeLowBatteryNotificationCancelled" +
                    " -> false",
            )
            lowBatterySectionEntered = false
            lowBatteryNotificationCancelled = false
            severeLowBatterySectionEntered = false
            severeLowBatteryNotificationCancelled = false
            lowBatteryNotificationAlertedForSevereLowBattery = false
        }

        if (extremeLowBatterySectionEntered && batteryLevel >= 4) {
            Log.d(TAG, "reset section guard for extreme low. batteryLevel:$batteryLevel")
            extremeLowBatterySectionEntered = false
            extremeLowNotification.mNotificationManager.cancelAsUser(
                "low_battery",
                R.string.extreme_low_battery_notification_title,
                UserHandle.ALL,
            )
        }

        if (eventList.isEmpty()) {
            return
        }

        if (eventList.contains(BatteryEventType.LOW_BATTERY)) {
            onLowBatteryEvent(batteryLevel, false)
            return
        }

        if (!eventList.contains(BatteryEventType.SEVERE_LOW_BATTERY)) {
            if (eventList.contains(BatteryEventType.EXTREME_LOW_BATTERY)) {
                if (globalSettings.getInt("extreme_low_power_mode_reminder_enabled", 1) == 0) {
                    Log.d(TAG, "onExtremeLowBatteryEvent: reminder is disable")
                    return
                }
                if (extremeLowBatterySectionEntered) {
                    return
                }
                extremeLowBatterySectionEntered = true
                lowBatteryNotification.mNotificationManager.cancelAsUser(
                    "low_battery",
                    3,
                    UserHandle.ALL,
                )
                lowBatteryNotificationCancelled = true
                severeLowBatteryNotification.cancel()
                severeLowBatteryNotificationCancelled = true

                extremeLowNotification.show()
            }
            return
        }

        if (!context.resources.getBoolean(R.bool.config_show_extreme_battery_saver_reminder)) {
            onLowBatteryEvent(batteryLevel, true)
            return
        }
        if (severeLowBatteryNotificationCancelled) {
            Log.d(TAG, "notification has been canceled, skip showing notification")
            return
        }
        if (globalSettings.getInt("low_power_mode_reminder_enabled", 1) == 0) {
            Log.d(TAG, "battery saver reminder has been disabled, skip showing notification")
            return
        }
        if (PowerUtils.isFlipendoEnabled(context.contentResolver)) {
            Log.d(TAG, "EBS has been enabled, skip showing notification")
            return
        }

        val subsequentEvent: Boolean
        if (severeLowBatterySectionEntered) {
            subsequentEvent = true
        } else {
            severeLowBatterySectionEntered = true
            lowBatteryNotification.mNotificationManager.cancelAsUser(
                "low_battery",
                3,
                UserHandle.ALL,
            )
            lowBatteryNotificationCancelled = true
            subsequentEvent = false
        }

        val isScheduled =
            isScheduledByPercentage() || (powerManager != null && powerManager.isPowerSaveMode)
        severeLowBatteryNotification.show(batteryLevel, isScheduled, subsequentEvent)
    }

    fun onLowBatteryEvent(batteryLevel: Int, isSevere: Boolean) {
        val alertForSevereLowBattery =
            !lowBatteryNotificationAlertedForSevereLowBattery && isSevere
        if (alertForSevereLowBattery) {
            lowBatteryNotificationCancelled = false
        }
        if (lowBatteryNotificationCancelled) {
            Log.d(TAG, "not showing notification -> notificationCanceled: true")
            return
        }
        if (globalSettings.getInt("low_power_mode_reminder_enabled", 1) == 0) {
            Log.d(TAG, "not showing notification -> isBatterySaverReminderDisabled: true")
            return
        }
        if (isScheduledByPercentage()) {
            Log.d(TAG, "not showing notification -> isScheduledByPercentage: true")
            return
        }
        if (powerManager != null && powerManager.isPowerSaveMode) {
            Log.d(TAG, "not showing notification -> isPowerSaveMode: true")
            return
        }

        var alert = false
        if (lowBatterySectionEntered) {
            alert = false
        } else {
            lowBatterySectionEntered = true
            uiEventLogger.log(LowBatteryWarningEvent.LOW_BATTERY_NOTIFICATION)
            alert = true
        }

        if (alertForSevereLowBattery) {
            lowBatteryNotificationAlertedForSevereLowBattery = true
            alert = true
        }

        val isFlipendoAggressive =
            try {
                val bundle =
                    context.applicationContext.contentResolver.call(
                        "com.google.android.flipendo.api",
                        "get_flipendo_state",
                        null,
                        null,
                    )
                if (bundle == null) {
                    Log.w(TAG, "contentResolver call Flipendo FLIPENDO_STATE_METHOD failed")
                    false
                } else {
                    bundle.getBoolean("is_flipendo_aggressive", false)
                }
            } catch (e: Exception) {
                Log.e(TAG, "flipendo not found", e)
                false
            }
        lowBatteryNotification.show(batteryLevel, alert, isFlipendoAggressive)
    }

    fun dispatchIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        executor.execute {
            when (action) {
                Intent.ACTION_POWER_CONNECTED -> cancelNotification()
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val isPowerSave = powerManager != null && powerManager.isPowerSaveMode
                    if (prevPowerSaveEnabledAsync != isPowerSave) {
                        uiEventLogger.log(
                            if (isPowerSave) BatteryMetricEvent.BATTERY_SAVER_ENABLED
                            else BatteryMetricEvent.BATTERY_SAVER_DISABLED
                        )
                        prevPowerSaveEnabledAsync = isPowerSave
                    }
                }
                "com.android.settingslib.fuelgauge.ACTION_SAVER_STATE_MANUAL_UPDATE" -> {
                    val enabled =
                        intent.getBooleanExtra("extra_power_save_mode_manual_enabled", false)
                    val reason =
                        intent.getIntExtra("extra_power_save_mode_manual_enabled_reason", 0)
                    uiEventLogger.logWithPosition(
                        if (enabled) BatteryMetricEvent.BATTERY_SAVER_ENABLED_REASON
                        else BatteryMetricEvent.BATTERY_SAVER_DISABLED_REASON,
                        0,
                        null,
                        reason,
                    )
                }
            }
        }
    }

    private companion object {
        private const val TAG = "LowPowerWarningsController"
    }
}
