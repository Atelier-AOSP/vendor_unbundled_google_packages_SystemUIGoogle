/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import android.app.ActivityManager
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.os.Build
import android.util.Log
import android.widget.Toast
import com.android.internal.logging.UiEventLogger
import com.android.settingslib.bluetooth.BluetoothCallback
import com.android.settingslib.bluetooth.BluetoothUtils
import com.android.settingslib.bluetooth.CachedBluetoothDevice
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.stylus.StylusManager
import com.android.systemui.stylus.StylusUiEvent
import com.google.android.systemui.res.R
import java.text.NumberFormat
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "StylusBluetoothPowerUI"
private const val TOAST_THROTTLE_MS = 1000L

class StylusBluetoothPowerUI
@Inject
constructor(
    private val context: Context,
    private val uiEventLogger: UiEventLogger,
    @Application private val coroutineScope: CoroutineScope,
) : StylusManager.StylusCallback, BluetoothCallback {

    private val chargeRegisteredDevices = mutableSetOf<String>()
    private var toastThrottleJob: Job? = null

    override fun onStylusBluetoothChargingStateChanged(
        inputDeviceId: Int,
        btDevice: BluetoothDevice,
        isCharging: Boolean,
    ) {
        // The first callback for a device reports its current state, not a change.
        if (!chargeRegisteredDevices.contains(btDevice.address)) {
            if (Build.IS_DEBUGGABLE) {
                Log.d(
                    TAG,
                    "Charging state has never been registered for ${btDevice.address}, " +
                        "will not show toast.",
                )
            }
            chargeRegisteredDevices.add(btDevice.address)
            return
        }

        val batteryLevel =
            BluetoothUtils.getIntMetaData(btDevice, BluetoothDevice.METADATA_MAIN_BATTERY)
        if (Build.IS_DEBUGGABLE) {
            Log.d(
                TAG,
                "Attempting to show toast for InputDevice $inputDeviceId. " +
                    "Charging: $isCharging, Battery: $batteryLevel",
            )
        }
        if (toastThrottleJob?.isCompleted == false) return
        toastThrottleJob = coroutineScope.launch {
            if (batteryLevel in 0..100) {
                showToast(
                    context.getString(
                        R.string.stylus_charging_text_percentage,
                        NumberFormat.getPercentInstance().format(batteryLevel / 100.0),
                    )
                )
            }
            uiEventLogger.logWithPosition(
                if (isCharging) StylusUiEvent.STYLUS_STARTED_CHARGING
                else StylusUiEvent.STYLUS_STOPPED_CHARGING,
                ActivityManager.getCurrentUser(),
                context.packageName,
                batteryLevel,
            )
            delay(TOAST_THROTTLE_MS)
        }
    }

    override fun onDeviceBondStateChanged(cachedDevice: CachedBluetoothDevice, bondState: Int) {
        if (bondState == BluetoothDevice.BOND_NONE) {
            chargeRegisteredDevices.remove(cachedDevice.device.address)
        }
    }

    private fun showToast(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
}
