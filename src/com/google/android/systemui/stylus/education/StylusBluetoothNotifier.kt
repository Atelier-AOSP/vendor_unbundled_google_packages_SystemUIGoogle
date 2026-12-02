/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus.education

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.NotificationChannels
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Asks the user to turn on Bluetooth so a paired stylus can connect. */
@SysUISingleton
class StylusBluetoothNotifier
@Inject
constructor(private val context: Context, private val notificationManager: NotificationManager) {

    fun showTurnOnBluetoothNotification() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
        val notification =
            Notification.Builder(context, NotificationChannels.HINTS)
                .setSmallIcon(com.android.systemui.res.R.drawable.ic_settings)
                .setContentTitle(
                    context.getString(R.string.stylus_turn_on_bluetooth_notification_title)
                )
                .setContentText(
                    context.getString(R.string.stylus_turn_on_bluetooth_notification_text)
                )
                .setContentIntent(
                    PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
                )
                .setAutoCancel(true)
                .setLocalOnly(true)
                .build()
        notificationManager.notify(TAG, NOTIFICATION_ID, notification)
    }

    companion object {
        private val TAG = StylusBluetoothNotifier::class.simpleName.orEmpty()
        private const val NOTIFICATION_ID = 1701
    }
}
