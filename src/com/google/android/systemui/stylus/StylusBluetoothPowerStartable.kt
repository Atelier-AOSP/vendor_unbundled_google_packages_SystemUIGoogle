/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import android.hardware.input.InputManager
import android.view.InputDevice
import com.android.settingslib.bluetooth.LocalBluetoothManager
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.flags.Flags
import com.android.systemui.stylus.StylusManager
import javax.inject.Inject

/** Shows a toast when the charging state of a Bluetooth stylus changes. */
@SysUISingleton
class StylusBluetoothPowerStartable
@Inject
constructor(
    private val stylusManager: StylusManager,
    private val stylusBluetoothPowerUi: StylusBluetoothPowerUI,
    private val inputManager: InputManager,
    private val bluetoothManager: LocalBluetoothManager?,
    private val featureFlags: FeatureFlags,
) : CoreStartable {

    override fun start() {
        if (!hostDeviceSupportsStylusInput()) return
        if (!featureFlags.isEnabled(Flags.ENABLE_STYLUS_CHARGING_UI)) return

        bluetoothManager?.eventManager?.registerCallback(stylusBluetoothPowerUi)
        stylusManager.registerCallback(stylusBluetoothPowerUi)
        stylusManager.startListener()
    }

    private fun hostDeviceSupportsStylusInput(): Boolean =
        inputManager.inputDeviceIds
            .asSequence()
            .mapNotNull { inputManager.getInputDevice(it) }
            .any { !it.isExternal && it.supportsSource(InputDevice.SOURCE_STYLUS) }
}
