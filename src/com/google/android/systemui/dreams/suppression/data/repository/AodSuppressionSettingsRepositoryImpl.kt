/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository

import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.util.settings.GlobalSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.google.android.systemui.dreams.suppression.data.model.AodSuppressionSettings
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

@SysUISingleton
class AodSuppressionSettingsRepositoryImpl
@Inject
constructor(
    private val globalSettings: GlobalSettings,
    @Background bgDispatcher: CoroutineDispatcher,
    @Background bgScope: CoroutineScope,
) {
    val settings: StateFlow<AodSuppressionSettings> =
        globalSettings
            .observerFlow(
                ENABLE_AOD_SUPPRESSION_WHILE_ANDROID_AUTO_CONNECTED,
                ENABLE_THERMAL_CONDITION_FOR_AOD_SUPPRESSION,
                ENABLE_METRICS_LOGGING_FOR_AOD_SUPPRESSION,
            )
            .onStart { emit(Unit) }
            .map { readAodSuppressionSettings() }
            .distinctUntilChanged()
            .flowOn(bgDispatcher)
            .stateIn(bgScope, SharingStarted.WhileSubscribed(5000), readAodSuppressionSettings())

    private fun readAodSuppressionSettings(): AodSuppressionSettings {
        val aodSuppression =
            globalSettings.getInt(ENABLE_AOD_SUPPRESSION_WHILE_ANDROID_AUTO_CONNECTED, -1)
        val thermalCondition =
            globalSettings.getInt(ENABLE_THERMAL_CONDITION_FOR_AOD_SUPPRESSION, -1)
        val metricsLogging = globalSettings.getInt(ENABLE_METRICS_LOGGING_FOR_AOD_SUPPRESSION, 1)
        Log.d(
            TAG,
            "Read AodSuppressionSettings: aodSuppression=$aodSuppression, " +
                "thermalCondition=$thermalCondition, metricsLogging=$metricsLogging",
        )
        return AodSuppressionSettings(
            isAodSuppressionEnabled = aodSuppression == 1,
            isThermalConditionEnabled = thermalCondition == 1,
            isMetricsLoggingEnabled = metricsLogging != 0,
        )
    }

    private companion object {
        const val TAG = "AodSuppressionSettingsRepo"
        const val ENABLE_AOD_SUPPRESSION_WHILE_ANDROID_AUTO_CONNECTED =
            "enable_aod_suppression_while_android_auto_connected"
        const val ENABLE_THERMAL_CONDITION_FOR_AOD_SUPPRESSION =
            "enable_thermal_condition_for_aod_suppression"
        const val ENABLE_METRICS_LOGGING_FOR_AOD_SUPPRESSION =
            "enable_metrics_logging_for_aod_suppression"
    }
}
