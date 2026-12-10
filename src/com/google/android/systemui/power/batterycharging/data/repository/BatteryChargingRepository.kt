/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.IBinder
import android.os.PatternMatcher
import android.os.UserHandle
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.user.data.repository.UserRepository
import com.android.systemui.util.settings.GlobalSettings
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.android.systemui.util.time.SystemClock
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.googlebattery.GoogleBatteryManager
import com.google.android.systemui.power.PowerExtManagerImpl
import com.google.android.systemui.power.PowerUtils
import com.google.android.systemui.power.batteryevent.repository.GoogleBatteryManagerWrapperImpl
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import vendor.google.google_battery.IGoogleBattery
import vendor.google.google_battery.PriorityChargingInfo

@SysUISingleton
class BatteryChargingRepository
@Inject
constructor(
    @Application private val context: Context,
    private val packageManager: PackageManager,
    private val globalSettings: GlobalSettings,
    private val secureSettings: SecureSettings,
    private val userRepository: UserRepository,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val powerExtManager: PowerExtManagerImpl,
    private val googleBatteryManager: GoogleBatteryManagerWrapperImpl,
    private val systemClock: SystemClock,
    @Background private val executor: Executor,
    @Background private val bgDispatcher: CoroutineDispatcher,
    @Application applicationScope: CoroutineScope,
) {
    data class BatteryState(
        val level: Int,
        val plugged: Boolean,
        val chargingStatus: Int,
        val status: Int,
    )

    val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val initialBatteryState: BatteryState by lazy {
        PowerUtils.getBatteryIntent(context)
            .map(::parseBatteryState)
            .orElse(BatteryState(level = 0, plugged = false, chargingStatus = -1, status = -1))
    }

    private val intent =
        Intent(ACTION_BATTERY_CHARGING)
            .setPackage(SETTINGS_INTELLIGENCE_PACKAGE)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    private val packageChangeEvents: Flow<Unit> = conflatedCallbackFlow {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    Log.d(TAG, "onReceive: ${intent.action}")
                    trySend(Unit)
                }
            }
        val packageFilter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
                addDataSchemeSpecificPart(
                    SETTINGS_INTELLIGENCE_PACKAGE,
                    PatternMatcher.PATTERN_LITERAL,
                )
            }
        context.registerReceiverForAllUsers(
            receiver,
            packageFilter,
            null,
            null,
            Context.RECEIVER_EXPORTED,
        )
        context.registerReceiverForAllUsers(
            receiver,
            IntentFilter(Intent.ACTION_BOOT_COMPLETED),
            null,
            null,
            Context.RECEIVER_EXPORTED,
        )
        trySend(Unit)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    val batteryState: StateFlow<BatteryState> =
        conflatedCallbackFlow {
                val receiver =
                    object : BroadcastReceiver() {
                        override fun onReceive(context: Context, intent: Intent) {
                            Log.d(TAG, "onReceive: ${intent.action}")
                            if (Intent.ACTION_BATTERY_CHANGED == intent.action) {
                                trySend(parseBatteryState(intent))
                            }
                        }
                    }
                broadcastDispatcher.registerReceiver(
                    receiver,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    executor,
                    UserHandle.ALL,
                )
                PowerUtils.getBatteryIntent(context).ifPresent { trySend(parseBatteryState(it)) }
                awaitClose { broadcastDispatcher.unregisterReceiver(receiver) }
            }
            .flowOn(bgDispatcher)
            .stateIn(applicationScope, SharingStarted.WhileSubscribed(), initialBatteryState)

    val isChargeLimitSettingEnabled: Flow<Boolean> =
        userRepository.selectedUserInfo
            .map { it.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                secureSettings
                    .observerFlow(userId, CHARGE_OPTIMIZATION_MODE)
                    .onStart { emit(Unit) }
                    .map { getChargeLimitEnabledSnapshot() }
            }
            .flowOn(bgDispatcher)
            .distinctUntilChanged()

    val isFeatureEnabled: Flow<Boolean> =
        globalSettings
            .observerFlow(BODEGA_ENABLED)
            .onStart { emit(Unit) }
            .map { globalSettings.getInt(BODEGA_ENABLED, 0) == 1 }
            .distinctUntilChanged()
            .flowOn(bgDispatcher)

    val isActivityAvailable: StateFlow<Boolean> =
        combine(
                userRepository.selectedUserInfo.map { it.id }.distinctUntilChanged(),
                packageChangeEvents,
            ) { userId, _ ->
                isActivityAvailable(userId)
            }
            .flowOn(bgDispatcher)
            .distinctUntilChanged()
            .onStart { Log.d(TAG, "isActivityAvailable flow started") }
            .stateIn(
                applicationScope,
                SharingStarted.WhileSubscribed(),
                isActivityAvailable(userRepository.getSelectedUserInfo().id),
            )

    val isAdaptiveChargingActive: Flow<Boolean> =
        batteryState
            .map {
                withGoogleBattery { it.chargingStageAndDeadline?.stage == CHARGING_STAGE_ACTIVE }
                    ?: false
            }
            .distinctUntilChanged()
            .flowOn(bgDispatcher)

    suspend fun getBatteryStateSnapshot(): BatteryState =
        withContext(bgDispatcher) {
            PowerUtils.getBatteryIntent(context).map(::parseBatteryState).orElseGet {
                initialBatteryState
            }
        }

    suspend fun getChargeLimitEnabledSnapshot(): Boolean =
        withContext(bgDispatcher) {
            PowerUtils.isChargeLimitEnabledForUser(
                secureSettings,
                userRepository.getSelectedUserInfo().id,
            )
        }

    suspend fun getBodegaInfo(): PriorityChargingInfo? = withGoogleBattery {
        // ??? The meaning of the argument is not recoverable.
        it.getPriorityChargingInfo(-1).also { info ->
            Log.d(TAG, "getBodegaInfo - deltaSoc: ${info.deltaSoc}")
        }
    }

    suspend fun setBodegaEnabled(enabled: Boolean) =
        withContext(bgDispatcher) {
            try {
                if (!powerExtManager.setMode(enabled)) {
                    return@withContext
                }
                globalSettings.putInt(BODEGA_ENABLED, if (enabled) 1 else 0)
                val timestamp = if (enabled) systemClock.currentTimeMillis() else 0L
                globalSettings.putString(BODEGA_ENABLED_TIMESTAMP_MS, timestamp.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error communicating with PowerExtManager", e)
            }
        }

    suspend fun updateEligibilityGlobalSetting(isEligible: Boolean) =
        withContext(bgDispatcher) {
            try {
                globalSettings.putInt(BODEGA_ELIGIBLE, if (isEligible) 1 else 0)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update global setting $BODEGA_ELIGIBLE", e)
            }
        }

    fun setWasEnabledBeforeUnplug(wasEnabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAS_ENABLED, wasEnabled).apply()
    }

    private fun isActivityAvailable(userId: Int): Boolean {
        val available =
            packageManager.resolveActivityAsUser(
                intent,
                PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE,
                userId,
            ) != null
        Log.d(TAG, "isActivityAvailable: available=$available (user $userId)")
        return available
    }

    private suspend fun <T> withGoogleBattery(action: (IGoogleBattery) -> T): T? =
        withContext(bgDispatcher) {
            val deathRecipient = IBinder.DeathRecipient { Log.e(TAG, "Service died!!") }
            val googleBattery = GoogleBatteryManager.initHalInterface(deathRecipient)
            if (googleBattery == null) {
                Log.w(TAG, "withGoogleBattery: googleBattery is null")
                return@withContext null
            }
            try {
                action(googleBattery)
            } catch (e: Exception) {
                Log.e(TAG, "withGoogleBattery: failed to run action", e)
                null
            } finally {
                try {
                    GoogleBatteryManager.destroyHalInterface(googleBattery, deathRecipient)
                } catch (e: Exception) {
                    Log.w(TAG, "withGoogleBattery: destroyHalInterface failed: ", e)
                }
            }
        }

    companion object {
        private const val TAG = "BatteryChargingRepository"

        const val PREFS_NAME = "bodega_prefs"
        const val KEY_WAS_ENABLED = "was_enabled"
        const val KEY_LAST_UNPLUG_TIMESTAMP_MS = "last_unplug_timestamp_ms"
        const val KEY_INTRO_SCREEN_SHOWN = "intro_screen_shown"

        const val BODEGA_ENABLED = "bodega_enabled"
        const val BODEGA_ENABLED_TIMESTAMP_MS = "bodega_enabled_timestamp_ms"
        const val BODEGA_ELIGIBLE = "bodega_eligible"

        private const val ACTION_BATTERY_CHARGING =
            "com.google.android.settings.intelligence.action.BATTERY_CHARGING"
        private const val SETTINGS_INTELLIGENCE_PACKAGE = "com.google.android.settings.intelligence"
        private const val CHARGING_STAGE_ACTIVE = "ACTIVE"
        private const val CHARGE_OPTIMIZATION_MODE = "charge_optimization_mode"

        private fun parseBatteryState(intent: Intent): BatteryState {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 0)
            return BatteryState(
                level = if (scale != 0) (level.toFloat() / scale * 100f).roundToInt() else -1,
                plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
                chargingStatus =
                    intent.getIntExtra(
                        BatteryManager.EXTRA_CHARGING_STATUS,
                        BatteryManager.CHARGING_POLICY_DEFAULT,
                    ),
                status =
                    intent.getIntExtra(
                        BatteryManager.EXTRA_STATUS,
                        BatteryManager.BATTERY_STATUS_UNKNOWN,
                    ),
            )
        }
    }
}
