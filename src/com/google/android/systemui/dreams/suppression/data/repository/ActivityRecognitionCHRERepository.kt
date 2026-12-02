/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository

import android.hardware.contexthub.HubEndpointInfo
import android.hardware.contexthub.HubEndpointLifecycleCallback
import android.hardware.contexthub.HubEndpointMessageCallback
import android.hardware.contexthub.HubEndpointSession
import android.hardware.contexthub.HubEndpointSessionResult
import android.hardware.contexthub.HubMessage
import android.hardware.location.ContextHubManager
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dreams.suppression.data.repository.ActivityRecognitionRepository
import com.android.systemui.log.LogBuffer
import com.android.systemui.log.core.Logger
import com.android.systemui.log.dagger.DreamLog
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.dreams.suppression.data.repository.model.ActivityRecognitionEventData
import com.google.android.systemui.dreams.suppression.data.repository.model.ActivityRecognitionEventData.ActivityType
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Reports activity recognition events from the CHRE activity recognition endpoint. */
@SysUISingleton
class ActivityRecognitionCHRERepository
@Inject
constructor(
    @Background scope: CoroutineScope,
    private val contextHubManager: ContextHubManager?,
    private val hubEndpointBuilder: HubEndpointBuilder,
    @DreamLog logBuffer: LogBuffer,
) : ActivityRecognitionRepository {
    private val logger = Logger(logBuffer, TAG)

    val activityRecognitionEvent: StateFlow<ActivityRecognitionEventData?> =
        conflatedCallbackFlow {
                val contextHubs = contextHubManager?.contextHubs ?: emptyList()
                if (contextHubManager == null || contextHubs.isEmpty()) {
                    close(IllegalStateException("no context hubs found"))
                    return@conflatedCallbackFlow
                }
                var endpointSession: HubEndpointSession? = null
                val lifecycleCallback =
                    object : HubEndpointLifecycleCallback {
                        override fun onSessionOpenRequest(
                            requester: HubEndpointInfo,
                            serviceDescriptor: String?,
                        ): HubEndpointSessionResult =
                            if (serviceDescriptor == SERVICE_DESCRIPTOR) {
                                HubEndpointSessionResult.accept()
                            } else {
                                HubEndpointSessionResult.reject("Not activity recognition")
                            }

                        override fun onSessionOpened(session: HubEndpointSession) {
                            logger.d({ "Session opened - serviceDescriptor=$str1 id=$int1" }) {
                                str1 = session.serviceDescriptor
                                int1 = session.id
                            }
                            endpointSession = session
                        }

                        override fun onSessionClosed(session: HubEndpointSession, reason: Int) {
                            logger.d({
                                "Session closed - serviceDescriptor=$str1 id=$int1 reason=$reason"
                            }) {
                                str1 = session.serviceDescriptor
                                int1 = session.id
                            }
                            endpointSession = null
                        }
                    }
                val messageCallback = HubEndpointMessageCallback { _, message: HubMessage ->
                    trySendWithFailureLogging(
                        ActivityRecognitionEventData.fromByteArray(message.messageBody),
                        "ActivityRecognitionEvent",
                    )
                }
                val endpoint = hubEndpointBuilder.build(lifecycleCallback, messageCallback)
                contextHubManager.registerEndpoint(endpoint)
                val endpoints = contextHubManager.findEndpoints(SERVICE_DESCRIPTOR)
                if (endpoints.isEmpty()) {
                    logger.w("did not find the activity recognition endpoint")
                    return@conflatedCallbackFlow
                }
                contextHubManager.openSession(
                    endpoint,
                    endpoints.first().hubEndpointInfo,
                    SERVICE_DESCRIPTOR,
                )
                awaitClose { endpointSession?.let { endpoint.closeSession(it) } }
            }
            .catch { logger.e(it.toString()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(), null)

    override val inVehicle: Flow<Boolean> = activityRecognitionEvent.map {
        it?.activityType == ActivityType.ACTIVITY_TYPE_IN_VEHICLE
    }

    private companion object {
        const val TAG = "ActivityRecognitionCHRERepository"
        const val SERVICE_DESCRIPTOR = "com.google.ar.activity_type"
    }
}
