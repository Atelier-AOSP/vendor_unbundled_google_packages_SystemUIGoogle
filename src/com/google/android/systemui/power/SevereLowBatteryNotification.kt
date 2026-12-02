/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power

import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.util.Log
import androidx.core.app.NotificationCompat
import com.android.internal.logging.UiEventLogger
import com.android.systemui.res.R as AR
import com.android.systemui.util.NotificationChannels
import com.google.android.systemui.res.R
import java.text.NumberFormat
import javax.inject.Inject

class SevereLowBatteryNotification
@Inject
constructor(
    val context: Context,
    val uiEventLogger: UiEventLogger,
    val keyguardManager: KeyguardManager,
) {
    val notificationManager: NotificationManager by lazy {
        context.getSystemService(NotificationManager::class.java)
    }

    fun show(batteryLevel: Int, isScheduled: Boolean, subsequentEvent: Boolean) {
        Log.d(
            TAG,
            "show() batteryLevel:$batteryLevel, scheduled:$isScheduled, subsequenceEvent:$subsequentEvent",
        )

        val title =
            context.getString(
                R.string.severe_battery_notification_title,
                NumberFormat.getPercentInstance().format(batteryLevel.toDouble() * 0.01),
            )
        val text =
            context.getString(
                if (isScheduled) R.string.severe_battery_notification_switch_text
                else R.string.severe_battery_notification_text
            )
        val bundle =
            Bundle(1).apply {
                putString(
                    "extra_severe_low_battery_notification",
                    if (isScheduled) "low_battery_notification_switch_to_ebs"
                    else "low_battery_notification_turn_on_ebs",
                )
            }
        val deleteIntent =
            PowerUtils.createPendingIntent(context, "PNW.dismissSevereLowBatteryWarning", bundle)

        val builder =
            NotificationCompat.Builder(context, NotificationChannels.BATTERY).apply {
                setSmallIcon(AR.drawable.ic_power_saver)
                setContentTitle(title)
                setContentText(text)
                setStyle(NotificationCompat.BigTextStyle().bigText(text))
                setDeleteIntent(deleteIntent)
                setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                setLocalOnly(true)

                if (keyguardManager.isDeviceLocked) {
                    setContentIntent(
                        PendingIntent.getActivity(
                            context,
                            0,
                            Intent("android.settings.BATTERY_SAVER_SETTINGS").apply {
                                flags =
                                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            },
                            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    )
                } else {
                    val actionText =
                        if (isScheduled) {
                            context.getString(R.string.severe_low_battery_dialog_switch_action_text)
                        } else {
                            context.getString(AR.string.battery_saver_start_action)
                        }
                    addAction(
                        0,
                        actionText,
                        PowerUtils.createPendingIntent(
                            context,
                            "systemui.power.action.START_FLIPENDO",
                            bundle,
                        ),
                    )
                }
                if (subsequentEvent) {
                    setOnlyAlertOnce(true)
                }
            }
        PowerUtils.overrideNotificationAppName(context, builder)
        notificationManager.notifyAsUser("low_battery", 3, builder.build(), UserHandle.ALL)
        logEvent(
            if (isScheduled) BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_SWITCH_TO_EBS
            else BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_TURN_ON_EBS
        )
    }

    fun logEvent(event: BatteryMetricEvent) {
        uiEventLogger.log(event)
        Log.d(TAG, "logEvent $event")
    }

    fun cancel() {
        Log.d(TAG, "cancel()")
        notificationManager.cancelAsUser("low_battery", 3, UserHandle.ALL)
    }

    fun dismiss(source: String?) {
        Log.d(TAG, "dismiss(), source: $source")
        when (source) {
            "low_battery_notification_turn_on_ebs" ->
                logEvent(BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_TURN_ON_EBS_DISMISS)
            "low_battery_notification_switch_to_ebs" ->
                logEvent(BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_SWITCH_TO_EBS_DISMISS)
        }
        cancel()
    }

    fun logStartFlipendo(source: String?) {
        Log.d(TAG, "logStartFlipendo() from $source")
        when (source) {
            "low_battery_notification_turn_on_ebs" ->
                logEvent(
                    BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_TURN_ON_EBS_CLICK_TURN_ON
                )
            "low_battery_notification_switch_to_ebs" ->
                logEvent(
                    BatteryMetricEvent.SEVERE_LOW_BATTERY_NOTIFICATION_SWITCH_TO_EBS_CLICK_SWITCH
                )
        }
    }

    private companion object {
        private const val TAG = "SevereLowBatteryNotification"
    }
}
