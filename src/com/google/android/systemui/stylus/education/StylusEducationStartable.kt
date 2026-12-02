/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus.education

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import com.android.settingslib.bluetooth.BluetoothUtils
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.flags.Flags
import com.android.systemui.log.DebugLogger.debugLog
import com.android.systemui.shared.hardware.hasInternalStylusSource
import com.android.systemui.statusbar.policy.DeviceProvisionedController
import com.android.systemui.stylus.StylusManager
import com.google.android.systemui.res.R
import javax.inject.Inject

/**
 * Starts the stylus pairing education when an internal stylus with education support is attached
 * and no such stylus is paired yet.
 */
@SysUISingleton
class StylusEducationStartable
@Inject
constructor(
    private val stylusManager: StylusManager,
    private val inputManager: InputManager,
    private val bluetoothAdapter: BluetoothAdapter?,
    private val featureFlags: FeatureFlags,
    private val context: Context,
    private val maestroCompanionStarter: MaestroCompanionStarter,
    private val deviceProvisionedController: DeviceProvisionedController,
    private val stylusBluetoothNotifier: StylusBluetoothNotifier,
) :
    CoreStartable,
    StylusManager.StylusCallback,
    DeviceProvisionedController.DeviceProvisionedListener {

    private var shouldStartEducationAfterProvisioning = false

    override fun start() {
        if (!featureFlags.isEnabled(Flags.ENABLE_STYLUS_EDUCATION)) return
        if (!inputManager.hasInternalStylusSource()) return

        if (!deviceProvisionedController.isDeviceProvisioned) {
            deviceProvisionedController.addCallback(this)
        }
        stylusManager.registerCallback(this)
        stylusManager.startListener()
    }

    override fun onStylusAdded(deviceId: Int) {
        val device = inputManager.getInputDevice(deviceId) ?: return

        if (
            bluetoothAdapter != null &&
                !device.isExternal &&
                stylusHasEducation(device) &&
                hasBluetoothPairedEducationStylus() &&
                !bluetoothAdapter.isEnabled
        ) {
            stylusBluetoothNotifier.showTurnOnBluetoothNotification()
            return
        }

        if (device.isExternal || !stylusHasEducation(device)) return
        if (hasBluetoothPairedEducationStylus()) return

        if (deviceProvisionedController.isDeviceProvisioned) {
            // ??? The release DebugLogger drops the messages.
            debugLog { "Starting stylus education" }
            maestroCompanionStarter.startMaestroCompanion(
                MaestroCompanionStarter.Address.PAIR_EDUCATION_STYLUS
            )
        } else {
            debugLog { "Deferring stylus education until provisioned" }
            shouldStartEducationAfterProvisioning = true
        }
    }

    override fun onDeviceProvisionedChanged() {
        if (!deviceProvisionedController.isDeviceProvisioned) return
        if (!shouldStartEducationAfterProvisioning) return

        deviceProvisionedController.removeCallback(this)
        shouldStartEducationAfterProvisioning = false
        // ??? The release DebugLogger drops the message.
        debugLog { "Starting deferred stylus education" }
        maestroCompanionStarter.startMaestroCompanion(
            MaestroCompanionStarter.Address.PAIR_EDUCATION_STYLUS
        )
    }

    private fun stylusHasEducation(device: InputDevice): Boolean =
        device.vendorId == context.resources.getInteger(R.integer.education_vendor_id) &&
            device.productId in context.resources.getIntArray(R.array.education_product_ids)

    private fun hasBluetoothPairedEducationStylus(): Boolean {
        val bondedDevices = bluetoothAdapter?.bondedDevices ?: return false
        // ??? Stock reads education_manufacturer here but never uses the value.
        context.getString(R.string.education_manufacturer)
        return bondedDevices.any {
            BluetoothUtils.getStringMetaData(it, BluetoothDevice.METADATA_DEVICE_TYPE) ==
                BluetoothDevice.DEVICE_TYPE_STYLUS
        }
    }
}
