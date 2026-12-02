/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.vpn

import android.content.res.Resources
import android.util.Log
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.res.R
import dagger.Lazy
import java.util.concurrent.Executor
import javax.inject.Inject

/** Starts the monitors that feed network and package changes to the Pixel VPN (Wildlife). */
@SysUISingleton
class AdaptivePPNService
@Inject
constructor(
    @Main resources: Resources,
    @Main private val uiExecutor: Executor,
    private val vpnNetworkMonitorWrapper: Lazy<VpnNetworkMonitor>,
    private val vpnPackageMonitorWrapper: Lazy<VpnPackageMonitor>,
) : CoreStartable {
    private val isVpnFeatureEnabled = resources.getBoolean(R.bool.config_pixel_vpn_enabled)
    private lateinit var vpnNetworkMonitor: VpnNetworkMonitor
    private lateinit var vpnPackageMonitor: VpnPackageMonitor

    init {
        Log.i(TAG, "Wildlife feature enabled is $isVpnFeatureEnabled")
    }

    override fun start() {
        if (!isVpnFeatureEnabled) {
            Log.d(TAG, "System config is off")
            return
        }
        startMonitorState()
    }

    private fun startMonitorState() {
        uiExecutor.execute {
            Log.i(TAG, "start monitors")
            vpnNetworkMonitor = vpnNetworkMonitorWrapper.get()
            vpnPackageMonitor = vpnPackageMonitorWrapper.get()
            vpnNetworkMonitor.destroy()
            vpnPackageMonitor.destroy()
            vpnNetworkMonitor.create()
            vpnPackageMonitor.create()
        }
    }

    private companion object {
        const val TAG = "AdaptivePPNService"
    }
}
