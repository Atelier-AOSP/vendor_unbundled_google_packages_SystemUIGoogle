/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.posturing.data.repository

import android.hardware.location.ContextHubClient
import android.hardware.location.ContextHubClientCallback
import android.hardware.location.ContextHubManager
import android.hardware.location.NanoAppMessage
import android.util.Log
import capo.Capo
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.communal.posturing.data.model.PositionState
import com.android.systemui.communal.posturing.data.repository.PosturingRepository
import com.android.systemui.communal.posturing.shared.model.ConfidenceLevel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.log.LogBuffer
import com.android.systemui.log.core.Logger
import com.android.systemui.log.dagger.CommunalLog
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.protobuf.InvalidProtocolBufferException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn

/** Reports the device position detected by the CHRE capo nanoapp. */
@SysUISingleton
class CapoCHRERepository
@Inject
constructor(
    @Application scope: CoroutineScope,
    @Background private val bgDispatcher: CoroutineDispatcher,
    private val contextHubManager: ContextHubManager?,
    @CommunalLog logBuffer: LogBuffer,
) : PosturingRepository {
    private val logger = Logger(logBuffer, TAG)

    override val positionState: Flow<PositionState> =
        conflatedCallbackFlow {
                val contextHubs = contextHubManager?.contextHubs ?: emptyList()
                if (contextHubManager == null || contextHubs.isEmpty()) {
                    close(IllegalStateException("no context hubs found"))
                    return@conflatedCallbackFlow
                }
                val callback =
                    object : ContextHubClientCallback() {
                        override fun onMessageFromNanoApp(
                            client: ContextHubClient,
                            message: NanoAppMessage,
                        ) {
                            if (message.nanoAppId != CAPO_NANOAPP_ID) return
                            try {
                                if (message.messageType != MESSAGE_TYPE_POSITION_DETECTED) {
                                    Log.e(TAG, "Unknown message type: ${message.messageType}")
                                    return
                                }
                                val position =
                                    Capo.PositionDetected.parseFrom(message.messageBody).result
                                logger.i({
                                    "received update from capo (orientations: $str1) " +
                                        "(stationary: $str2)"
                                }) {
                                    str1 =
                                        position.orientationsList.joinToString(
                                            prefix = "[",
                                            postfix = "]",
                                        ) {
                                            "${it.orientation}(${it.confidenceLevel})"
                                        }
                                    str2 =
                                        "${position.stationaryData.stationaryType}" +
                                            "(${position.stationaryData.confidenceLevel})"
                                }
                                val stationaryData =
                                    if (position.hasStationaryData()) position.stationaryData
                                    else null
                                val stationaryType =
                                    stationaryData?.stationaryType ?: position.stationaryType
                                val confidenceLevel =
                                    stationaryData?.confidenceLevel
                                        ?: Capo.ConfidenceLevel.CONFIDENCE_LEVEL_HIGH
                                val stationary =
                                    when (stationaryType) {
                                        Capo.StationaryType.STATIONARY_FULLY ->
                                            ConfidenceLevel.Positive(confidenceLevel.asFloat())
                                        Capo.StationaryType.STATIONARY_NOT_STATIONARY ->
                                            ConfidenceLevel.Negative(confidenceLevel.asFloat())
                                        else -> ConfidenceLevel.Unknown
                                    }
                                trySendWithFailureLogging(
                                    PositionState(stationary, parsePosturedEvent(position)),
                                    TAG,
                                    "failed to send updated position state downstream",
                                )
                            } catch (e: InvalidProtocolBufferException) {
                                Log.e(TAG, "Invalid protocol buffer", e)
                            }
                        }

                        override fun onNanoAppLoaded(client: ContextHubClient, nanoAppId: Long) {
                            if (nanoAppId == CAPO_NANOAPP_ID) {
                                client.sendMessageToNanoApp(startMessage())
                            }
                        }
                    }
                val client =
                    contextHubManager.createClient(
                        contextHubs.first(),
                        callback,
                        bgDispatcher.asExecutor(),
                    )
                logger.i("starting capo detector")
                client.sendMessageToNanoApp(startMessage())
                awaitClose {
                    logger.i("stopping capo detector")
                    client.sendMessageToNanoApp(
                        NanoAppMessage.createMessageToNanoApp(
                            CAPO_NANOAPP_ID,
                            MESSAGE_TYPE_STOP,
                            ByteArray(0),
                        )
                    )
                    client.close()
                }
            }
            .flowOn(bgDispatcher)
            .catch {
                Log.e(TAG, "Error in capo detector", it)
                emit(PositionState())
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 0)

    /**
     * The most confident postured orientation as a positive confidence, else the most confident
     * other orientation as a negative one.
     */
    private fun parsePosturedEvent(position: Capo.DevicePosition): ConfidenceLevel {
        val postured =
            position.orientationsList
                .filter { it.orientation.isPostured() }
                .maxByOrNull { it.confidence() }
        if (postured != null) return ConfidenceLevel.Positive(postured.confidence())
        val other = position.orientationsList.maxByOrNull { it.confidence() }
        return if (other == null) {
            ConfidenceLevel.Unknown
        } else {
            ConfidenceLevel.Negative(other.confidence())
        }
    }

    private fun startMessage(): NanoAppMessage =
        NanoAppMessage.createMessageToNanoApp(CAPO_NANOAPP_ID, MESSAGE_TYPE_START, ByteArray(0))

    private companion object {
        const val TAG = "CapoCHRERepository"
        const val CAPO_NANOAPP_ID = 0x476f6f676c001020L
        const val MESSAGE_TYPE_START = 101
        const val MESSAGE_TYPE_STOP = 102
        const val MESSAGE_TYPE_POSITION_DETECTED = 200
    }
}

private fun Capo.DeviceOrientationType.isPostured(): Boolean =
    when (this) {
        Capo.DeviceOrientationType.ORIENTATION_ON_BOTTOM_EDGE_POSTURED,
        Capo.DeviceOrientationType.ORIENTATION_ON_BOTTOM_EDGE,
        Capo.DeviceOrientationType.ORIENTATION_ON_RIGHT_EDGE_POSTURED,
        Capo.DeviceOrientationType.ORIENTATION_ON_RIGHT_EDGE,
        Capo.DeviceOrientationType.ORIENTATION_ON_LEFT_EDGE_POSTURED,
        Capo.DeviceOrientationType.ORIENTATION_ON_LEFT_EDGE -> true
        else -> false
    }

/** The reported confidence when the level is unset, else the fixed value of the level. */
private fun Capo.DeviceOrientation.confidence(): Float =
    when (confidenceLevel) {
        Capo.ConfidenceLevel.UNRECOGNIZED,
        Capo.ConfidenceLevel.CONFIDENCE_LEVEL_UNSPECIFIED -> confidence.coerceIn(0f, 1f)
        else -> confidenceLevel.asFloat()
    }

fun Capo.ConfidenceLevel.asFloat(): Float =
    when (this) {
        Capo.ConfidenceLevel.CONFIDENCE_LEVEL_LOW -> 0.2f
        Capo.ConfidenceLevel.CONFIDENCE_LEVEL_MEDIUM -> 0.5f
        Capo.ConfidenceLevel.CONFIDENCE_LEVEL_HIGH -> 1.0f
        else -> 0f
    }
