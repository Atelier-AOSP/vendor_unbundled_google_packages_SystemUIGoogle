/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power

import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.os.ServiceManager
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import google.hardware.power.extension.pixel.IPowerExt
import javax.inject.Inject

/** Switches the Pixel power HAL extension's BODEGA mode. */
@SysUISingleton
class PowerExtManagerImpl @Inject constructor() {
    private var powerHalExt: IPowerExt? = null

    private val deathRecipient = IBinder.DeathRecipient {
        Log.w(TAG, "Power HAL service died. Resetting interface.")
        powerHalExt = null
    }

    fun setMode(enabled: Boolean): Boolean {
        val powerExt = getOrInitPowerExt() ?: return false
        return try {
            powerExt.setMode(MODE_BODEGA, enabled)
            Log.d(TAG, "Successfully set BODEGA to $enabled")
            true
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to set BODEGA to $enabled", e)
            false
        } finally {
            destroyPowerExt(powerExt)
        }
    }

    private fun getOrInitPowerExt(): IPowerExt? {
        if (powerHalExt != null) {
            Log.d(TAG, "Skip init - Power HAL extension exists.")
            return powerHalExt
        }
        return try {
            val extension =
                Binder.allowBlocking(ServiceManager.waitForDeclaredService(POWER_HAL_SERVICE))
                    ?.extension ?: return null
            IPowerExt.Stub.asInterface(extension).also {
                extension.linkToDeath(deathRecipient, 0)
                powerHalExt = it
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize power hal extension service", e)
            powerHalExt = null
            null
        }
    }

    private fun destroyPowerExt(powerExt: IPowerExt) {
        try {
            powerExt.asBinder()?.unlinkToDeath(deathRecipient, 0)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unlink death recipient", e)
        }
        powerHalExt = null
    }

    private companion object {
        const val TAG = "PowerExtManager"
        const val POWER_HAL_SERVICE = "android.hardware.power.IPower/default"
        const val MODE_BODEGA = "BODEGA"
    }
}
