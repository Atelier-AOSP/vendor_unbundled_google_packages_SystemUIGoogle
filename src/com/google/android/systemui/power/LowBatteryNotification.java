/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power;

import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;

import androidx.core.app.NotificationCompat;

import com.android.systemui.util.NotificationChannels;

import com.google.android.systemui.res.R;

import java.text.NumberFormat;

public class LowBatteryNotification {
    final Context mContext;
    final KeyguardManager mKeyguardManager;
    final NotificationManager mNotificationManager;

    public LowBatteryNotification(Context context) {
        mContext = context;
        mKeyguardManager = context.getSystemService(KeyguardManager.class);
        mNotificationManager = context.getSystemService(NotificationManager.class);
    }

    // ??? name: R8 inlined this into LowPowerWarningsController.onLowBatteryEvent.
    void show(int batteryLevel, boolean alert, boolean isFlipendoAggressive) {
        String title =
                mContext.getString(
                        R.string.low_battery_notification_title,
                        NumberFormat.getPercentInstance().format(batteryLevel * 0.01));
        String text =
                mContext.getString(
                        isFlipendoAggressive
                                ? R.string.low_battery_notification_text_ebs
                                : R.string.low_battery_notification_text);
        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(mContext, NotificationChannels.BATTERY)
                        .setSmallIcon(com.android.systemui.res.R.drawable.ic_power_saver)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                        .setOnlyAlertOnce(!alert)
                        .setDeleteIntent(
                                PowerUtils.createPendingIntent(
                                        mContext, "PNW.dismissedWarning", null))
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setLocalOnly(true);
        if (isFlipendoAggressive && mKeyguardManager.isDeviceLocked()) {
            builder.setContentIntent(
                    PendingIntent.getActivity(
                            mContext,
                            0,
                            new Intent("android.settings.BATTERY_SAVER_SETTINGS")
                                    .setFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                                    | Intent.FLAG_ACTIVITY_CLEAR_TASK),
                            PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            builder.addAction(
                    0,
                    mContext.getString(
                            com.android.systemui.res.R.string.battery_saver_start_action),
                    PowerUtils.createPendingIntent(mContext, "PNW.startSaver", null));
        }
        PowerUtils.overrideNotificationAppName(mContext, builder);
        mNotificationManager.notifyAsUser("low_battery", 3, builder.build(), UserHandle.ALL);
    }
}
