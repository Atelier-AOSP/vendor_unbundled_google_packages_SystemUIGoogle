/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.util.Log
import com.android.internal.logging.UiEventLogger
import com.android.systemui.CoreStartable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.dreams.suppression.data.model.AodSuppressionSettings
import com.google.android.systemui.dreams.suppression.data.model.CarConnectionState
import com.google.android.systemui.dreams.suppression.data.repository.AndroidAutoConnectionRepositoryImpl
import com.google.android.systemui.dreams.suppression.data.repository.AodSuppressionSettingsRepositoryImpl
import com.google.android.systemui.dreams.suppression.data.repository.AodSuppressionThermalStatusRepositoryImpl
import com.google.android.systemui.dreams.suppression.logging.AodSuppressionUiEvent
import com.google.android.systemui.power.PowerUtils
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/** Suppresses ambient display while Android Auto projection is connected. */
@SysUISingleton
class AndroidAutoAodSuppressionStartable
@Inject
constructor(
    private val connectionRepository: AndroidAutoConnectionRepositoryImpl,
    private val settingsRepository: AodSuppressionSettingsRepositoryImpl,
    private val thermalRepository: AodSuppressionThermalStatusRepositoryImpl,
    private val powerManager: PowerManager,
    private val uiEventLogger: UiEventLogger,
    private val broadcastDispatcher: BroadcastDispatcher,
    @Application private val context: Context,
    @Background private val bgScope: CoroutineScope,
) : CoreStartable {

    private val pluggedTypeFlow: Flow<Int>
        get() = conflatedCallbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        trySend(intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0))
                    }
                }
            broadcastDispatcher.registerReceiver(
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            val batteryIntent = PowerUtils.getBatteryIntent(context).orElse(null)
            trySend(batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0)
            awaitClose { broadcastDispatcher.unregisterReceiver(receiver) }
        }

    override fun start() {
        bgScope.launch {
            settingsRepository.settings
                .flatMapLatest { createSuppressionFlow(it) }
                .distinctUntilChanged()
                .collect { suppress ->
                    Log.d(
                        TAG,
                        "suppressAmbientDisplay(token=$SUPPRESSION_TOKEN, suppress=$suppress)",
                    )
                    uiEventLogger.log(
                        if (suppress) {
                            AodSuppressionUiEvent.AOD_SUPPRESSION_ACTION_SUPPRESSED
                        } else {
                            AodSuppressionUiEvent.AOD_SUPPRESSION_ACTION_RESTORED
                        }
                    )
                    powerManager.suppressAmbientDisplay(SUPPRESSION_TOKEN, suppress)
                }
        }
        bgScope.launch {
            settingsRepository.settings
                .flatMapLatest { settings ->
                    if (settings.isMetricsLoggingEnabled) createMetricsLoggingFlow()
                    else flowOf(null)
                }
                .distinctUntilChanged()
                .collect { event ->
                    if (event != null) {
                        Log.d(TAG, "Logging UiEvent: $event")
                        uiEventLogger.log(event)
                    }
                }
        }
    }

    private fun createSuppressionFlow(settings: AodSuppressionSettings): Flow<Boolean> {
        if (!settings.isAodSuppressionEnabled) {
            return flowOf(false)
        }
        return connectionRepository.connectionState.flatMapLatest { connectionState ->
            if (
                connectionState is CarConnectionState.Connected &&
                    settings.isThermalConditionEnabled
            ) {
                thermalRepository.thermalStatus.map {
                    shouldSuppress(settings, connectionState, it)
                }
            } else {
                flowOf(shouldSuppress(settings, connectionState, null))
            }
        }
    }

    private fun createMetricsLoggingFlow(): Flow<AodSuppressionUiEvent?> =
        connectionRepository.connectionState.flatMapLatest { connectionState ->
            if (connectionState is CarConnectionState.Connected) {
                combine(
                        thermalRepository.thermalStatus.filterNotNull(),
                        pluggedTypeFlow.distinctUntilChanged(),
                    ) { thermalStatus, pluggedType ->
                        getMetricsUiEvent(thermalStatus, pluggedType)
                    }
                    .onStart { emit(AodSuppressionUiEvent.AOD_SUPPRESSION_METRICS_CONNECTED) }
            } else {
                flowOf(AodSuppressionUiEvent.AOD_SUPPRESSION_METRICS_DISCONNECTED)
            }
        }

    private fun getMetricsUiEvent(thermalStatus: Int, pluggedType: Int): AodSuppressionUiEvent? =
        when (pluggedType) {
            0 /* not plugged in */ ->
                thermalStatus.toUiEvent(
                    AodSuppressionUiEvent.AOD_SUPPRESSION_NOT_CHARGING_THERMAL_NONE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_NOT_CHARGING_THERMAL_LIGHT,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_NOT_CHARGING_THERMAL_MODERATE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_NOT_CHARGING_THERMAL_SEVERE_OR_HIGHER,
                )
            BatteryManager.BATTERY_PLUGGED_AC,
            BatteryManager.BATTERY_PLUGGED_USB ->
                thermalStatus.toUiEvent(
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRED_THERMAL_NONE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRED_THERMAL_LIGHT,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRED_THERMAL_MODERATE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRED_THERMAL_SEVERE_OR_HIGHER,
                )
            BatteryManager.BATTERY_PLUGGED_WIRELESS ->
                thermalStatus.toUiEvent(
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRELESS_THERMAL_NONE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRELESS_THERMAL_LIGHT,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRELESS_THERMAL_MODERATE,
                    AodSuppressionUiEvent.AOD_SUPPRESSION_WIRELESS_THERMAL_SEVERE_OR_HIGHER,
                )
            else -> {
                Log.w(TAG, "Unsupported pluggedType: $pluggedType, skip metrics logging.")
                null
            }
        }

    private fun Int.toUiEvent(
        none: AodSuppressionUiEvent,
        light: AodSuppressionUiEvent,
        moderate: AodSuppressionUiEvent,
        severeOrHigher: AodSuppressionUiEvent,
    ): AodSuppressionUiEvent =
        when {
            this <= PowerManager.THERMAL_STATUS_NONE -> none
            this == PowerManager.THERMAL_STATUS_LIGHT -> light
            this == PowerManager.THERMAL_STATUS_MODERATE -> moderate
            else -> severeOrHigher
        }

    private companion object {
        const val TAG = "AAodSuppression"
        const val SUPPRESSION_TOKEN = "com.google.android.systemui.dreams.suppression.AndroidAuto"

        fun shouldSuppress(
            settings: AodSuppressionSettings,
            connectionState: CarConnectionState,
            thermalStatus: Int?,
        ): Boolean {
            if (!settings.isAodSuppressionEnabled) {
                Log.d(TAG, "shouldSuppress=false: isAodSuppressionEnabled=false")
                return false
            }
            if (connectionState !is CarConnectionState.Connected) {
                Log.d(TAG, "shouldSuppress=false: connectionState=$connectionState")
                return false
            }
            if (!settings.isThermalConditionEnabled) {
                Log.d(TAG, "shouldSuppress=true: isThermalConditionEnabled=false")
                return true
            }
            val shouldSuppress =
                thermalStatus != null && thermalStatus >= PowerManager.THERMAL_STATUS_LIGHT
            Log.d(TAG, "shouldSuppress=$shouldSuppress: thermalStatus=$thermalStatus")
            return shouldSuppress
        }
    }
}
