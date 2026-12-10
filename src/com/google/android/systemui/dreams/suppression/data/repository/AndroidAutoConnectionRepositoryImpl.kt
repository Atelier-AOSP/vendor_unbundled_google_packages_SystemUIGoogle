/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.dreams.suppression.data.model.CarConnectionState
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** Tracks whether Android Auto projection is connected, via the androidx.car.app provider. */
@SysUISingleton
class AndroidAutoConnectionRepositoryImpl
@Inject
constructor(
    @Application private val context: Context,
    broadcastDispatcher: BroadcastDispatcher,
    @Background private val bgHandler: Handler,
    @Background bgDispatcher: CoroutineDispatcher,
    @Application scope: CoroutineScope,
) {
    private val contentObserverEvents: Flow<Unit> = conflatedCallbackFlow {
        Log.d(TAG, "Register ContentObserver for CarConnection URI")
        var isRegistered = false
        val observer =
            object : ContentObserver(bgHandler) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    Log.d(TAG, "ContentObserver onChange for URI: $uri")
                    trySend(Unit)
                }
            }
        try {
            context.contentResolver.registerContentObserver(CAR_CONNECTION_URI, true, observer)
            isRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register ContentObserver for CarConnection URI", e)
        }
        awaitClose {
            if (isRegistered) {
                Log.d(TAG, "Unregister ContentObserver for CarConnection URI")
                try {
                    context.contentResolver.unregisterContentObserver(observer)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to unregister ContentObserver for CarConnection URI", e)
                }
            }
        }
    }

    private val refreshEvents: Flow<Unit> =
        merge(
                broadcastDispatcher.broadcastFlow(IntentFilter(ACTION_CAR_CONNECTION_UPDATED)),
                contentObserverEvents,
            )
            .onStart { emit(Unit) }

    val connectionState: StateFlow<CarConnectionState> =
        refreshEvents
            .mapLatest { queryCarConnectionState() }
            .distinctUntilChanged()
            .flowOn(bgDispatcher)
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), CarConnectionState.Disconnected)

    private fun queryCarConnectionState(): CarConnectionState =
        try {
            context.contentResolver
                .query(CAR_CONNECTION_URI, CAR_STATE_PROJECTION, null, null, null)
                ?.use { cursor ->
                    val columnIndex =
                        if (cursor.moveToFirst()) cursor.getColumnIndex(CAR_CONNECTION_STATE)
                        else -1
                    if (columnIndex == -1) {
                        CarConnectionState.Disconnected
                    } else {
                        val connectionType = cursor.getInt(columnIndex)
                        val state =
                            if (connectionType == CONNECTION_TYPE_PROJECTION) {
                                CarConnectionState.Connected
                            } else {
                                CarConnectionState.Disconnected
                            }
                        Log.d(
                            TAG,
                            "Queried CarConnection state: connectionType=$connectionType " +
                                "-> state=$state",
                        )
                        state
                    }
                } ?: CarConnectionState.Disconnected
        } catch (e: Exception) {
            Log.w(TAG, "Error querying CarConnection state, fallback to Disconnected", e)
            CarConnectionState.Disconnected
        }

    private companion object {
        const val TAG = "AndroidAutoConnectionRepo"

        // androidx.car.app.connection.CarConnection, which SystemUI doesn't link.
        const val ACTION_CAR_CONNECTION_UPDATED =
            "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"
        const val CAR_CONNECTION_STATE = "CarConnectionState"
        const val CONNECTION_TYPE_PROJECTION = 2

        val CAR_CONNECTION_URI: Uri =
            Uri.Builder()
                .scheme(ContentResolver.SCHEME_CONTENT)
                .authority("androidx.car.app.connection")
                .build()
        val CAR_STATE_PROJECTION = arrayOf(CAR_CONNECTION_STATE)
    }
}
