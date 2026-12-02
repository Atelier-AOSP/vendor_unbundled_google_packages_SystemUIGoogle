/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.UserHandle
import android.text.TextUtils
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.broadcast.BroadcastSender
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.settings.UserFileManager
import com.android.systemui.settings.UserTracker
import com.android.systemui.util.Assert
import java.util.concurrent.Executor
import javax.inject.Inject

/** Tells the Pixel VPN when the default network changes. */
@SysUISingleton
class VpnNetworkMonitor
@Inject
constructor(
    private val connectivityManager: ConnectivityManager,
    private val broadcastSender: BroadcastSender,
    private val broadcastDispatcher: BroadcastDispatcher,
    @Main private val uiExecutor: Executor,
    @Background private val executor: Executor,
    private val userFileManager: UserFileManager,
    private val userTracker: UserTracker,
) {
    private var isRegistered = false
    private val networkCallback = MyNetworkStatusCallback()

    private val userTrackerCallback =
        object : UserTracker.Callback {
            override fun onUserChanged(newUser: Int, userContext: Context) {
                if (isNetworkMonitorEnabled()) {
                    registerNetworkCallback()
                } else {
                    unregisterNetworkCallback()
                }
            }
        }

    private val broadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (TextUtils.equals(intent.action, ACTION_UPDATE_NETWORK_MONITOR)) {
                    setNetworkMonitorEnabled(
                        intent.getBooleanExtra(EXTRA_UPDATE_NETWORK_MONITOR_STATUS, true)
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
            broadcastReceiver,
            IntentFilter(ACTION_UPDATE_NETWORK_MONITOR),
            uiExecutor,
            UserHandle.ALL,
            Context.RECEIVER_EXPORTED,
            PERMISSION_UPDATE_NETWORK_MONITOR,
        )
        val enabled = isNetworkMonitorEnabled()
        Log.i(TAG, "NetworkMonitor - create, enabled is $enabled")
        if (enabled) {
            registerNetworkCallback()
        }
        userTracker.addCallback(userTrackerCallback, uiExecutor)
    }

    fun destroy() {
        userTracker.removeCallback(userTrackerCallback)
        unregisterNetworkCallback()
        broadcastDispatcher.unregisterReceiverForUser(broadcastReceiver, UserHandle.ALL)
        Log.i(TAG, "NetworkMonitor - destroy, enabled is ${isNetworkMonitorEnabled()}")
    }

    private fun isNetworkMonitorEnabled(): Boolean =
        sharedPreferences.getBoolean(KEY_NETWORK_MONITOR_ENABLED, true)

    private fun setNetworkMonitorEnabled(enabled: Boolean) {
        Assert.isMainThread()
        Log.i(TAG, "setNetworkMonitorEnabled $enabled")
        if (enabled) {
            registerNetworkCallback()
        } else {
            unregisterNetworkCallback()
        }
        sharedPreferences.edit().putBoolean(KEY_NETWORK_MONITOR_ENABLED, enabled).apply()
    }

    private fun registerNetworkCallback() {
        Assert.isMainThread()
        if (isRegistered) {
            return
        }
        executor.execute { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        isRegistered = true
    }

    private fun unregisterNetworkCallback() {
        Assert.isMainThread()
        if (!isRegistered) {
            return
        }
        executor.execute { connectivityManager.unregisterNetworkCallback(networkCallback) }
        isRegistered = false
    }

    private fun notifyNetworkChange() {
        if (DEBUG) {
            Log.d(TAG, "notifyNetworkChange")
        }
        broadcastSender.sendBroadcast(
            Intent(ACTION_WIFI_STATE_CHANGED).setClassName(WILDLIFE_PACKAGE, WILDLIFE_VPN_RECEIVER)
        )
    }

    private inner class MyNetworkStatusCallback : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) {
            notifyNetworkChange()
        }

        override fun onLost(network: Network) {
            notifyNetworkChange()
        }
    }

    private companion object {
        const val TAG = "VpnNetworkMonitor"
        val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

        const val PREFS_FILE_NAME = "network_monitor_index"
        const val KEY_NETWORK_MONITOR_ENABLED = "network_monitor_enabled"

        const val ACTION_UPDATE_NETWORK_MONITOR =
            "com.google.android.wildlife.action.UPDATE_NETWORK_MONITOR"
        const val EXTRA_UPDATE_NETWORK_MONITOR_STATUS =
            "com.google.android.wildlife.extra.UPDATE_NETWORK_MONITOR_STATUS"
        const val PERMISSION_UPDATE_NETWORK_MONITOR =
            "com.google.android.wildlife.permission.UPDATE_NETWORK_MONITOR"

        const val WILDLIFE_PACKAGE = "com.google.android.apps.privacy.wildlife"
        const val ACTION_WIFI_STATE_CHANGED =
            "com.google.android.apps.privacy.wildlife.WIFI_STATE_CHANGED"
        const val WILDLIFE_VPN_RECEIVER =
            "com.google.android.apps.privacy.wildlife.receiver.WildlifeVpnReceiver"
    }
}
