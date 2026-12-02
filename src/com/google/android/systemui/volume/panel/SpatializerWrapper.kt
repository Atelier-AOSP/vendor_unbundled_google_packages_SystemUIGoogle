/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel

import android.bluetooth.BluetoothAdapter
import android.media.AudioDeviceAttributes
import android.media.AudioManager
import android.media.Spatializer
import com.android.settingslib.bluetooth.LocalBluetoothManager
import com.google.android.settingslib.dcservice.DcServiceClient

/** [Spatializer] that also asks DC-Service whether a Bluetooth device can track the head. */
class SpatializerWrapper(
    audioManager: AudioManager,
    private val dcServiceClient: DcServiceClient,
    private val localBluetoothManager: LocalBluetoothManager?,
) : Spatializer(audioManager) {

    private val spatializer: Spatializer = audioManager.spatializer

    override fun hasHeadTracker(device: AudioDeviceAttributes): Boolean {
        if (!spatializer.hasHeadTracker(device)) {
            return false
        }
        if (!BluetoothAdapter.checkBluetoothAddress(device.address)) {
            return true
        }
        val bluetoothDevice =
            localBluetoothManager?.bluetoothAdapter?.getRemoteDevice(device.address) ?: return true
        return dcServiceClient.isHeadTrackingAvailable(bluetoothDevice)
    }
}
