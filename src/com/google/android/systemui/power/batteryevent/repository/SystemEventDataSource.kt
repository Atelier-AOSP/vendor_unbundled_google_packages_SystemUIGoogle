/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryevent.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.util.settings.GlobalSettings
import com.google.android.systemui.power.batteryevent.aidl.BatteryEventType
import com.google.android.systemui.power.batteryevent.common.BatteryEventSubscriber
import com.google.android.systemui.power.batteryevent.common.EventDataType
import com.google.android.systemui.power.batteryevent.common.FrameworkApiDataType
import com.google.android.systemui.power.batteryevent.common.HalDataType
import com.google.android.systemui.power.batteryevent.common.SettingsDataType
import com.google.android.systemui.power.batteryevent.common.data.BatteryExtras
import com.google.android.systemui.power.batteryevent.common.data.EventData
import com.google.android.systemui.power.batteryevent.common.data.FrameworkApiEventData
import com.google.android.systemui.power.batteryevent.common.data.HalEventData
import com.google.android.systemui.power.batteryevent.common.data.SettingsEventData
import com.google.android.systemui.power.batteryevent.common.data.SystemEventData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SystemEventDataSource(
    private val context: Context,
    private val halDataSource: HalDataSource,
    private val settingsDataSource: SettingsDataSource,
    private val frameworkDataSource: FrameworkDataSource,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val backgroundDispatcher: CoroutineDispatcher,
    private val applicationScope: CoroutineScope,
    private val globalSettings: GlobalSettings,
) : BroadcastReceiver() {
    private var subscribers: List<BatteryEventSubscriber> = emptyList()
    private var onEventSourceUpdate: (SystemEventData, List<BatteryEventType>) -> Unit = { _, _ -> }
    private val actionToEventDataTypesCache = mutableMapOf<String, List<EventDataType>>()
    private val uriToEventDataTypesCache = mutableMapOf<String, List<EventDataType>>()
    private val settingsObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                Log.d(TAG, "settingsObserver.onChange: $uri")
                if (uri == null) return
                applicationScope.launch { processUriChange(uri) }
            }
        }
    private var lastSystemEventData =
        SystemEventData(
            intentAction = "",
            plugged = EventData(0),
            batteryScale = EventData(0),
            batteryLevel = EventData(0),
            chargingStatus = EventData(0),
            maxChargingCurrent = EventData(0),
            maxChargingVoltage = EventData(0),
            batteryStatus = EventData(0),
            halEventData = HalEventData(EventData(0), EventData(false), EventData(false)),
            settingsEventData =
                SettingsEventData(EventData(0), EventData(0), EventData(false), EventData(false)),
            frameworkApiEventData = FrameworkApiEventData(EventData(false), EventData(false)),
        )

    fun subscribe(
        subscribers: List<BatteryEventSubscriber>,
        onEventSourceUpdate: (SystemEventData, List<BatteryEventType>) -> Unit,
    ) {
        this.subscribers = subscribers
        this.onEventSourceUpdate = onEventSourceUpdate
        val filter = IntentFilter()
        val contentUris = linkedSetOf<Uri>()
        subscribers.forEach { subscriber ->
            subscriber.actions.forEach { filter.addAction(it) }
            contentUris.addAll(subscriber.contentUris)
        }
        broadcastDispatcher.registerReceiver(this, filter)
        contentUris.forEach {
            globalSettings.registerContentObserverAsync(it, false, settingsObserver)
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val intentAction = intent?.action
        if (intent == null || intentAction.isNullOrEmpty()) {
            Log.w(TAG, "onReceive, unexpected intent $intent")
            return
        }
        Log.d(TAG, "onReceive: $intentAction")
        applicationScope.launch { processIntent(context, intent, intentAction) }
    }

    private suspend fun processIntent(
        context: Context,
        receivedIntent: Intent,
        intentAction: String,
    ) =
        withContext(backgroundDispatcher) {
            val batteryIntent =
                if (intentAction == Intent.ACTION_BATTERY_CHANGED) {
                    receivedIntent
                } else {
                    context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                }
            if (batteryIntent == null) {
                Log.w(TAG, "no battery sticky intent")
                return@withContext
            }
            updateState(intentAction, null, BatteryExtras(batteryIntent))
        }

    private suspend fun processUriChange(uri: Uri) =
        withContext(backgroundDispatcher) {
            val batteryIntent =
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryIntent == null) {
                Log.i(TAG, "no battery sticky intent for uri change")
                return@withContext
            }
            updateState(null, uri, BatteryExtras(batteryIntent))
        }

    private fun updateState(intentAction: String?, uri: Uri?, extras: BatteryExtras) {
        val eventDataTypes = buildList {
            if (intentAction != null) addAll(getEventDataTypesForAction(intentAction))
            if (uri != null) addAll(getEventDataTypesForUri(uri))
        }
        halDataSource.update(eventDataTypes.filterIsInstance<HalDataType>(), extras.plugged)
        settingsDataSource.update(eventDataTypes.filterIsInstance<SettingsDataType>())
        frameworkDataSource.update(eventDataTypes.filterIsInstance<FrameworkApiDataType>())

        val last = lastSystemEventData
        val updatedEventData =
            SystemEventData(
                intentAction = intentAction ?: CONTENT_OBSERVER_UPDATE,
                plugged = last.plugged.update(extras.plugged),
                batteryScale = last.batteryScale.update(extras.scale),
                batteryLevel = last.batteryLevel.update(extras.level),
                chargingStatus = last.chargingStatus.update(extras.chargingStatus),
                maxChargingCurrent = last.maxChargingCurrent.update(extras.maxChargingCurrent),
                maxChargingVoltage = last.maxChargingVoltage.update(extras.maxChargingVoltage),
                batteryStatus = last.batteryStatus.update(extras.status),
                halEventData =
                    HalEventData(
                        last.halEventData.dockDefendStatus.update(
                            halDataSource.lastGoogleBatteryDockDefendStatus
                        ),
                        last.halEventData.tempDefendEventData.update(
                            halDataSource.lastTempDefendStatus
                        ),
                        last.halEventData.dwellDefendEventData.update(
                            halDataSource.lastDwellDefendStatus
                        ),
                    ),
                settingsEventData =
                    SettingsEventData(
                        last.settingsEventData.dockDefenderBypass.update(
                            settingsDataSource.lastDockDefenderByPass
                        ),
                        last.settingsEventData.chargingLimitSettings.update(
                            settingsDataSource.lastChargingLimitSettings
                        ),
                        last.settingsEventData.dndState.update(settingsDataSource.lastDndState),
                        last.settingsEventData.airplaneState.update(
                            settingsDataSource.lastAirplaneState
                        ),
                    ),
                frameworkApiEventData =
                    FrameworkApiEventData(
                        last.frameworkApiEventData.batterySaverState.update(
                            frameworkDataSource.lastBatterySaverState
                        ),
                        last.frameworkApiEventData.extremeBatterySaverState.update(
                            frameworkDataSource.lastExtremeBatterySaverState
                        ),
                    ),
            )
        Log.d(TAG, "updatedEventData: $updatedEventData")
        // Content URI updates are always dispatched.
        if (
            intentAction != null &&
                intentAction != UsbManager.ACTION_USB_PORT_COMPLIANCE_CHANGED &&
                updatedEventData == lastSystemEventData
        ) {
            Log.d(TAG, "extra doesn't changed, no need to onEventSourceUpdate")
            return
        }
        lastSystemEventData = updatedEventData
        onEventSourceUpdate(updatedEventData, BatteryEventType.entries)
    }

    private fun getEventDataTypesForAction(intentAction: String): List<EventDataType> =
        actionToEventDataTypesCache.getOrPut(intentAction) {
            subscribers
                .filter { it.actions.contains(intentAction) }
                .flatMap { it.eventDataType }
                .distinct()
        }

    private fun getEventDataTypesForUri(uri: Uri): List<EventDataType> {
        val uriString = uri.toString()
        return uriToEventDataTypesCache.getOrPut(uriString) {
            subscribers
                .filter { subscriber -> subscriber.contentUris.any { it.toString() == uriString } }
                .flatMap { it.eventDataType }
                .distinct()
        }
    }

    private fun <T : Any> EventData<T>.update(newValue: T): EventData<T> =
        if (value == newValue) {
            apply { isChanged = false }
        } else {
            EventData(newValue).apply { isChanged = true }
        }

    private companion object {
        const val TAG = "SystemEventDataSource"
        const val CONTENT_OBSERVER_UPDATE = "content_observer_update"
    }
}
