/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.common

import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.condition.Condition
import com.android.systemui.statusbar.policy.DeviceProvisionedController
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met once the device is provisioned. */
class DeviceProvisionedCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val deviceProvisionedController: DeviceProvisionedController,
) : Condition(scope), DeviceProvisionedController.DeviceProvisionedListener {

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        onDeviceProvisionedChanged()
        deviceProvisionedController.addCallback(this)
    }

    override fun stop() {
        deviceProvisionedController.removeCallback(this)
    }

    override fun onDeviceProvisionedChanged() {
        updateCondition(deviceProvisionedController.isDeviceProvisioned)
    }
}
