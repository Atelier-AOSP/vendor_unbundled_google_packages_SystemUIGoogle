/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.UserHandle
import android.text.TextUtils
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.broadcast.BroadcastSender
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.settings.UserFileManager
import com.android.systemui.settings.UserTracker
import javax.inject.Inject

/** Tells Settings about newly installed packages so the Pixel VPN can offer to exclude them. */
@SysUISingleton
class VpnPackageMonitor
@Inject
constructor(
    private val context: Context,
    private val broadcastSender: BroadcastSender,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val userFileManager: UserFileManager,
    private val userTracker: UserTracker,
) {
    private var isRegistered = false

    private val packageMonitorBroadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (!TextUtils.equals(intent.action, Intent.ACTION_PACKAGE_ADDED)) {
                    return
                }
                val packageName = intent.data?.schemeSpecificPart ?: return
                notifyPackageAdded(packageName)
            }
        }

    private val wildlifeFeatureBroadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (TextUtils.equals(intent.action, ACTION_UPDATE_PACKAGE_MONITOR)) {
                    setPackageMonitorEnabled(
                        intent.getBooleanExtra(EXTRA_UPDATE_PACKAGE_MONITOR_STATUS, true)
                    )
                }
            }
        }

    private val sharedPreferences: SharedPreferences
        get() =
            userFileManager.getSharedPreferences(
                PREFS_FILE_NAME,
                Context.MODE_PRIVATE,
                userTracker.userId,
            )

    fun create() {
        broadcastDispatcher.registerReceiver(
            wildlifeFeatureBroadcastReceiver,
            IntentFilter(ACTION_UPDATE_PACKAGE_MONITOR),
            null,
            UserHandle.ALL,
            Context.RECEIVER_EXPORTED,
            PERMISSION_UPDATE_PACKAGE_MONITOR,
        )
        val enabled = sharedPreferences.getBoolean(KEY_PACKAGE_MONITOR_ENABLED, true)
        Log.i(TAG, "isPackageMonitorEnabled is $enabled")
        if (enabled) {
            registerPackageMonitorReceiver()
        }
    }

    fun destroy() {
        broadcastDispatcher.unregisterReceiverForUser(
            wildlifeFeatureBroadcastReceiver,
            UserHandle.ALL,
        )
        unregisterPackageMonitorReceiver()
    }

    private fun setPackageMonitorEnabled(enabled: Boolean) {
        Log.i(TAG, "setPackageMonitorEnabled $enabled")
        if (enabled) {
            registerPackageMonitorReceiver()
        } else {
            unregisterPackageMonitorReceiver()
        }
        sharedPreferences.edit().putBoolean(KEY_PACKAGE_MONITOR_ENABLED, enabled).apply()
    }

    private fun registerPackageMonitorReceiver() {
        if (isRegistered) {
            return
        }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addDataScheme("package")
            }
        context.registerReceiver(packageMonitorBroadcastReceiver, filter)
        isRegistered = true
    }

    private fun unregisterPackageMonitorReceiver() {
        if (isRegistered) {
            context.unregisterReceiver(packageMonitorBroadcastReceiver)
            isRegistered = false
        }
    }

    private fun notifyPackageAdded(packageName: String) {
        if (DEBUG) {
            Log.d(TAG, "notifyPackageAdded")
        }
        broadcastSender.sendBroadcast(
            Intent(ACTION_NOTIFY_PACKAGE_ADDED)
                .setPackage(SETTINGS_PACKAGE)
                .putExtra(EXTRA_NEW_PACKAGE_NAME, packageName),
            PERMISSION_VPN_APP_EXCLUSION_LAUNCH,
        )
    }

    private companion object {
        const val TAG = "VpnPackageMonitor"
        val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

        const val PREFS_FILE_NAME = "package_monitor_index"
        const val KEY_PACKAGE_MONITOR_ENABLED = "package_monitor_enabled"

        const val ACTION_UPDATE_PACKAGE_MONITOR =
            "com.google.android.wildlife.action.UPDATE_PACKAGE_MONITOR"
        const val EXTRA_UPDATE_PACKAGE_MONITOR_STATUS =
            "com.google.android.wildlife.extra.UPDATE_PACKAGE_MONITOR_STATUS"
        const val PERMISSION_UPDATE_PACKAGE_MONITOR =
            "com.google.android.wildlife.permission.UPDATE_PACKAGE_MONITOR"

        const val SETTINGS_PACKAGE = "com.android.settings"
        const val ACTION_NOTIFY_PACKAGE_ADDED =
            "com.google.android.settings.action.NOTIFY_PACKAGE_ADDED"
        const val EXTRA_NEW_PACKAGE_NAME = "com.google.android.wildlife.extra.NEW_PACKAGE_NAME"
        const val PERMISSION_VPN_APP_EXCLUSION_LAUNCH =
            "com.google.android.wildlife.permission.VPN_APP_EXCLUSION_LAUNCH"
    }
}
