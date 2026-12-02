/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power;

import android.app.NotificationManager;
import android.content.Context;
import android.os.UserHandle;

import androidx.core.app.NotificationCompat;

import com.android.internal.logging.UiEventLogger;
import com.android.systemui.util.NotificationChannels;

import com.google.android.systemui.res.R;

public class ExtremeLowBatteryNotification {
    final Context mContext;
    final NotificationManager mNotificationManager;
    final UiEventLogger mUiEventLogger;

    public ExtremeLowBatteryNotification(Context context, UiEventLogger uiEventLogger) {
        mContext = context;
        mUiEventLogger = uiEventLogger;
        mNotificationManager = context.getSystemService(NotificationManager.class);
    }

    // ??? name: R8 inlined this into LowPowerWarningsController.onBatteryEventUpdate.
    void show() {
        String title = mContext.getString(R.string.extreme_low_battery_notification_title);
        String text = mContext.getString(R.string.extreme_low_battery_notification_text);
        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(mContext, NotificationChannels.BATTERY)
                        .setSmallIcon(R.drawable.ic_battery_extreme_low)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                        .setContentTitle(title)
                        .setContentText(text)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC);
        PowerUtils.overrideNotificationAppName(mContext, builder);
        mNotificationManager.notifyAsUser(
                "low_battery",
                R.string.extreme_low_battery_notification_title,
                builder.build(),
                UserHandle.ALL);
        if (mUiEventLogger != null) {
            mUiEventLogger.log(BatteryMetricEvent.EXTREME_LOW_BATTERY_NOTIFICATION);
        }
    }
}
