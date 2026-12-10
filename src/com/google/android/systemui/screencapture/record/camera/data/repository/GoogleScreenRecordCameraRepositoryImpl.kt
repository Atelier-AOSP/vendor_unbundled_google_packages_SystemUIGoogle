/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screencapture.record.camera.data.repository

import android.graphics.Path
import android.util.Size
import android.view.Surface
import com.android.systemui.screencapture.common.ScreenCapture
import com.android.systemui.screencapture.common.ScreenCaptureScope
import com.android.systemui.screencapture.record.camera.data.model.StreamConfiguration
import com.android.systemui.screencapture.record.camera.data.repository.ScreenRecordCameraRepository
import com.android.systemui.screencapture.record.camera.shared.model.CameraState
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.screenrecord.service.camera.ICameraStreamCallback
import com.google.android.systemui.screenrecord.service.camera.ScreenRecordCameraManager
import com.google.android.systemui.screenrecord.service.camera.StreamContext
import com.google.android.systemui.screenrecord.service.camera.StreamSize
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** Camera overlay of the screen recorder, backed by the Pixel camera stream provider service. */
@ScreenCaptureScope
class GoogleScreenRecordCameraRepositoryImpl
@Inject
constructor(@ScreenCapture scope: CoroutineScope, private val manager: ScreenRecordCameraManager) :
    ScreenRecordCameraRepository {

    override val errors: Flow<Int> = conflatedCallbackFlow {
        val listener = ScreenRecordCameraManager.ErrorListener { trySend(it) }
        manager.addErrorListener(listener)
        awaitClose { manager.removeErrorListener(listener) }
    }

    override val state: StateFlow<CameraState> =
        conflatedCallbackFlow {
                val listener = ScreenRecordCameraManager.StreamStateListener {
                    trySend(it.toCameraState())
                }
                manager.addStreamStateListener(listener)
                awaitClose { manager.removeStreamStateListener(listener) }
            }
            .stateIn(scope, SharingStarted.Eagerly, manager.currentStreamState.toCameraState())

    override val isConnected: StateFlow<Boolean> =
        conflatedCallbackFlow {
                val listener = ScreenRecordCameraManager.ServiceConnectedListener { trySend(it) }
                manager.addServiceConnectedListener(listener)
                awaitClose { manager.removeServiceConnectedListener(listener) }
            }
            .stateIn(scope, SharingStarted.Eagerly, manager.isConnected)

    override val cameraSubjectBounds: StateFlow<Path?> =
        conflatedCallbackFlow {
                val listener = ScreenRecordCameraManager.SubjectRegionListener {
                    trySend(it.boundaryPath)
                }
                manager.addSubjectRegionListener(listener)
                awaitClose { manager.removeSubjectRegionListener(listener) }
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    override val isBackgroundColorAvailable: StateFlow<Boolean> =
        conflatedCallbackFlow {
                val listener =
                    ScreenRecordCameraManager.BackgroundColorAvailabilityChangedListener {
                        trySend(it)
                    }
                manager.addBackgroundColorAvailabilityChangedListener(listener)
                awaitClose { manager.removeBackgroundColorAvailabilityChangedListener(listener) }
            }
            .onStart { emit(isBackgroundColorSupported()) }
            .stateIn(scope, SharingStarted.Eagerly, false)

    override suspend fun connect() {
        manager.connect()
    }

    override suspend fun disconnect() {
        manager.disconnect()
    }

    override suspend fun startStream(
        surface: Surface,
        size: Size,
        @Surface.Rotation displayRotation: Int,
    ) {
        manager.startStream(
            surface,
            StreamSize().apply {
                width = size.width
                height = size.height
            },
        )
    }

    override suspend fun stopStream() {
        manager.stopStream()
    }

    override suspend fun isCameraSupported(): Boolean =
        manager.getSupportedFeatures()?.isCameraSupported == true

    override suspend fun isOnTapSupported(): Boolean =
        manager.getSupportedFeatures()?.isOnTapSupported == true

    override suspend fun isBackgroundColorSupported(): Boolean =
        manager.getSupportedFeatures()?.isBackgroundColorSupported == true

    override suspend fun getStreamConfiguration(
        displayUniqueId: String?,
        @Surface.Rotation displayRotation: Int,
    ): StreamConfiguration? {
        val configuration =
            manager.prepareStream(
                StreamContext().apply {
                    displayUId = displayUniqueId
                    displayOrientation = displayRotation
                }
            ) ?: return null
        val cameraStreamSize = configuration.cameraStreamSize ?: return null
        val outputStreamSize = configuration.outputStreamSize ?: return null
        return StreamConfiguration(cameraStreamSize.toSize(), outputStreamSize.toSize())
    }

    override suspend fun setBackgroundColor(color: Int) {
        manager.setBackgroundColor(color)
    }

    override suspend fun onTap() {
        manager.onTap()
    }
}

private fun StreamSize.toSize() = Size(width, height)

private fun Int.toCameraState(): CameraState =
    when (this) {
        ICameraStreamCallback.STREAM_STATE_STARTING -> CameraState.Starting
        ICameraStreamCallback.STREAM_STATE_STARTED -> CameraState.Started
        ICameraStreamCallback.STREAM_STATE_STOPPING -> CameraState.Stopping
        ICameraStreamCallback.STREAM_STATE_STOPPED -> CameraState.Stopped
        ICameraStreamCallback.STREAM_STATE_UNAVAILABLE -> CameraState.Unavailable
        else -> error("Unknown state=$this")
    }
