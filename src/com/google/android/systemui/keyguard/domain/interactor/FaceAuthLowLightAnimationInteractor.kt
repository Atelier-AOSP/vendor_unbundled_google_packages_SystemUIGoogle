/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import android.content.pm.PackageManager
import android.graphics.Point
import android.os.Build
import com.android.systemui.CoreStartable
import com.android.systemui.biometrics.domain.interactor.FacePropertyInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.google.android.systemui.keyguard.data.repository.FaceAuthLowLightRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Drives the low light face authentication illumination requested by the face HAL. */
@SysUISingleton
class FaceAuthLowLightAnimationInteractor
@Inject
constructor(
    @Background private val bgScope: CoroutineScope,
    private val packageManager: PackageManager,
    private val deviceStateInteractor: FaceAuthLowLightDeviceStateInteractor,
    facePropertyInteractor: FacePropertyInteractor,
    private val repository: FaceAuthLowLightRepository,
) : CoreStartable {
    val isVisible: StateFlow<Boolean> = repository.isVisible
    val color: StateFlow<Int> = repository.color
    val alpha: StateFlow<Float> = repository.alpha
    val rampSpeedMs: StateFlow<Int> = repository.rampSpeedMs
    val sensorLocation: StateFlow<Point?> = facePropertyInteractor.sensorLocation

    override fun start() {
        if (Build.IS_DEBUGGABLE && packageManager.hasSystemFeature(PackageManager.FEATURE_FACE)) {
            startFaceHalConnection()
            startSendingDeviceStateUpdates()
        }
    }

    private fun startFaceHalConnection() {
        bgScope.launch { repository.activate() }
    }

    private fun startSendingDeviceStateUpdates() {
        bgScope.launch {
            deviceStateInteractor.deviceState.collect {
                repository.trySendingDeviceStateToFaceHal(it)
            }
        }
    }
}
