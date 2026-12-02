/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository

import android.content.Context
import android.hardware.contexthub.HubEndpoint
import android.hardware.contexthub.HubEndpointLifecycleCallback
import android.hardware.contexthub.HubEndpointMessageCallback
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import javax.inject.Inject

@SysUISingleton
class HubEndpointBuilder @Inject constructor(@Application private val context: Context) {
    fun build(
        lifecycleCallback: HubEndpointLifecycleCallback,
        messageCallback: HubEndpointMessageCallback,
    ): HubEndpoint =
        HubEndpoint.Builder(context)
            .setLifecycleCallback(lifecycleCallback)
            .setMessageCallback(messageCallback)
            .build()
}
