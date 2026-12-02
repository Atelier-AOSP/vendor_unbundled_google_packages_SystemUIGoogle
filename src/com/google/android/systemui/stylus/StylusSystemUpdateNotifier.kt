/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.hardware.input.InputManager
import android.os.Build
import android.os.SystemUpdateManager
import android.provider.Settings
import android.util.Log
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.util.NotificationChannels
import com.google.android.systemui.res.R
import java.util.Optional
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineDispatcher

private const val KEY_HAS_NOTIFICATION_BEEN_SENT = "hasNotificationBeenSent_udc"
private const val NOTIFICATION_ID = 1701

/** Posts a one-time notification pointing to system update after the first stylus use. */
class StylusSystemUpdateNotifier
@Inject
constructor(
    private val context: Context,
    private val notificationManager: NotificationManager,
    private val inputManager: InputManager,
    private val optionalSystemUpdateManager: Optional<SystemUpdateManager>,
    @Named(StylusModule.STYLUS_SHARED_PREFERENCES) private val sharedPreferences: SharedPreferences,
    @Named(StylusModule.OS_VERSION) private val osVersion: Int,
    @Background private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun tryNotifySystemUpdateForStylus() {
        val shouldNotify = shouldNotifySystemUpdate()
        if (Build.IS_DEBUGGABLE) Log.d(TAG, "shouldNotifySystemUpdate=$shouldNotify")
        if (!shouldNotify) return

        val intent = Intent(Settings.ACTION_SYSTEM_UPDATE_SETTINGS)
        val notification =
            Notification.Builder(context, NotificationChannels.ALERTS)
                .setSmallIcon(com.android.systemui.res.R.drawable.ic_settings)
                .setContentTitle(
                    context.getString(R.string.stylus_system_update_notification_title)
                )
                .setContentText(context.getString(R.string.stylus_system_update_notification_text))
                .setContentIntent(
                    PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
                )
                .setAutoCancel(true)
                .setLocalOnly(true)
                .build()
        notificationManager.notify(TAG, NOTIFICATION_ID, notification)
        sharedPreferences.edit().putBoolean(KEY_HAS_NOTIFICATION_BEEN_SENT, true).apply()
    }

    @Suppress("RedundantSuspendModifier")
    private suspend fun shouldNotifySystemUpdate(): Boolean {
        if (sharedPreferences.getBoolean(KEY_HAS_NOTIFICATION_BEEN_SENT, false)) return false
        // ??? Stock always answers false here: R8 folded the rest of the check (the only use
        // of inputManager, optionalSystemUpdateManager, osVersion and ioDispatcher) to a
        // constant, so the original condition is not recoverable.
        return false
    }

    companion object {
        private val TAG = StylusSystemUpdateNotifier::class.simpleName.orEmpty()
    }
}
