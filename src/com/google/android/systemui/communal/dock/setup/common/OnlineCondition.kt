/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.common

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met while a Wi-Fi network is available. */
class OnlineCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val connectivityManager: ConnectivityManager,
) : Condition(scope) {

    private var isOnline = false

    private val networkRequest =
        NetworkRequest.Builder()
            .clearCapabilities()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

    private val networkCallback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateState(true)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                updateState(hasWifi(networkCapabilities))
            }

            override fun onLost(network: Network) {
                updateState(false)
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        connectivityManager.registerNetworkCallback(networkRequest, networkCallback)
        updateState(
            hasWifi(connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork))
        )
    }

    override fun stop() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }

    private fun hasWifi(networkCapabilities: NetworkCapabilities?): Boolean =
        networkCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    private fun updateState(isOnline: Boolean) {
        if (isOnline == this.isOnline) return
        this.isOnline = isOnline
        updateCondition(isOnline)
    }
}
