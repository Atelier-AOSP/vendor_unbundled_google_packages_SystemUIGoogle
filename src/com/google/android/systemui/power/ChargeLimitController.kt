/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power

import android.content.Intent
import android.database.ContentObserver
import android.os.IBinder
import android.os.UserHandle
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.android.systemui.settings.UserTracker
import com.android.systemui.util.settings.SecureSettings
import com.google.android.systemui.power.batteryevent.repository.GoogleBatteryManagerWrapperImpl
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vendor.google.google_battery.BatteryChargingPolicy
import vendor.google.google_battery.IGoogleBattery

class ChargeLimitController(
    val secureSettings: SecureSettings,
    val userTracker: UserTracker,
    val backgroundDispatcher: CoroutineDispatcher,
    val googleBatteryManagerWrapper: GoogleBatteryManagerWrapperImpl,
) {
    val backgroundCoroutineScope = CoroutineScope(backgroundDispatcher + SupervisorJob())

    @VisibleForTesting
    val chargeLimitObserver =
        object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                if (selfChange) return
                Log.d(TAG, "ChargeLimitObserver onChange")
                updateChargingPolicy()
            }
        }

    private var isObserverRegistered = false

    init {
        registerChargeLimitObserver()
    }

    private fun registerChargeLimitObserver() {
        if (isObserverRegistered) {
            Log.w(TAG, "registerChargeLimitObserver: Observer already registered, skipping.")
            return
        }
        try {
            secureSettings.registerContentObserverForUserAsync(
                "charge_optimization_mode",
                chargeLimitObserver,
                UserHandle.USER_ALL,
            )
            isObserverRegistered = true
            Log.d(TAG, "registerChargeLimitObserver: completed")
        } catch (e: Exception) {
            Log.e(TAG, "registerChargeLimitObserver failed", e)
        }
        updateChargingPolicy()
    }

    private fun withGoogleBattery(action: (IGoogleBattery) -> Unit): Boolean {
        val deathRecipient = IBinder.DeathRecipient { Log.e(TAG, "Service died!!") }
        val googleBattery = googleBatteryManagerWrapper.initHalInterface(deathRecipient)
        if (googleBattery == null) {
            Log.w(TAG, "withGoogleBattery: googleBattery is null")
            return true
        }
        return try {
            action(googleBattery)
            true
        } catch (e: Exception) {
            Log.e(TAG, "withGoogleBattery: failed to run action", e)
            false
        } finally {
            try {
                googleBatteryManagerWrapper.destroyHalInterface(googleBattery, deathRecipient)
            } catch (e: Exception) {
                Log.w(TAG, "withGoogleBattery: destroyHalInterface failed: ", e)
            }
        }
    }

    fun setChargingPolicy(policy: Int) {
        backgroundCoroutineScope.launch { applyChargingPolicy(policy) }
    }

    suspend fun applyChargingPolicy(policy: Int): Boolean =
        withContext(backgroundDispatcher) {
            withGoogleBattery { battery -> battery.setChargingPolicy(policy) }
        }

    fun dispatchIntent(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                Log.d(TAG, "dispatchIntent: ${intent.action}")
                updateChargingPolicy()
            }
        }
    }

    fun onUserSwitched() {
        Log.d(TAG, "onUserSwitched")
        updateChargingPolicy()
    }

    fun updateChargingPolicy() {
        val userId = userTracker.userId
        val isChargeLimitEnabled = PowerUtils.isChargeLimitEnabledForUser(secureSettings, userId)
        Log.d(
            TAG,
            "updateChargingPolicy - current user= $userId, charge limit= $isChargeLimitEnabled",
        )
        setChargingPolicy(
            if (isChargeLimitEnabled) {
                BatteryChargingPolicy.LONGLIFE
            } else {
                BatteryChargingPolicy.DEFAULT
            }
        )
    }

    companion object {
        private const val TAG = "ChargeLimitController"
    }
}
