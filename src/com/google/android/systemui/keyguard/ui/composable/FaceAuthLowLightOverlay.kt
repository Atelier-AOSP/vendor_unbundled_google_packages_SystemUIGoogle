/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.composable

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.ui.composable.DeviceEntryOverlay
import com.android.systemui.keyguard.ui.composable.OverlayWindowState
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryOverlayRequest
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryOverlayViewModel
import com.google.android.systemui.keyguard.domain.interactor.FaceAuthLowLightAnimationInteractor
import com.google.android.systemui.keyguard.ui.viewmodel.FaceAuthLowLightViewModel
import com.google.android.systemui.surfaceeffects.compose.activeIlluminationEffect
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationShaderConfig
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationTimingConfig
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Lights up the screen around the face sensor while face authentication runs in low light. */
@SysUISingleton
class FaceAuthLowLightOverlay
@Inject
constructor(
    interactor: FaceAuthLowLightAnimationInteractor,
    private val factory: FaceAuthLowLightViewModel.Factory,
) : DeviceEntryOverlay {

    override val windowState: Flow<OverlayWindowState> =
        interactor.isVisible.map { isVisible ->
            OverlayWindowState(shouldAddWindow = isVisible, shouldConsumeTouches = false)
        }

    override val enter: EnterTransition = EnterTransition.None

    override val exit: ExitTransition = ExitTransition.None

    override val handleEnterAndExitAnimationsInContent: Boolean = true

    override val viewModelFactory: DeviceEntryOverlayViewModel.Factory
        get() = factory

    @Composable
    override fun Content(
        modifier: Modifier,
        viewModel: DeviceEntryOverlayViewModel,
        coroutineContext: CoroutineContext,
        onHideOverlayFinished: () -> Unit,
    ) {
        viewModel as FaceAuthLowLightViewModel
        val color = viewModel.color
        val alpha = viewModel.alpha
        val rampSpeedMs = viewModel.rampSpeedMs
        val sensorLocation = viewModel.sensorLocation

        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .activeIlluminationEffect(
                        config =
                            if (sensorLocation != null) {
                                ActiveIlluminationShaderConfig(
                                    glowColor = color,
                                    maxAlpha = alpha,
                                    originX = sensorLocation.x.toFloat(),
                                    originY = sensorLocation.y.toFloat(),
                                )
                            } else {
                                ActiveIlluminationShaderConfig(glowColor = color, maxAlpha = alpha)
                            },
                        timingConfig =
                            timingConfig(
                                rampSpeedMs.coerceIn(MIN_RAMP_SPEED_MS, MAX_RAMP_SPEED_MS)
                            ),
                        isAnimating =
                            remember(viewModel) {
                                { viewModel.visibilityRequest == DeviceEntryOverlayRequest.SHOW }
                            },
                        onAnimationFinished = onHideOverlayFinished,
                    )
        )
    }

    private companion object {
        // ??? Stock folds these constants; the names are reconstructed.
        const val MIN_RAMP_SPEED_MS = 100
        const val MAX_RAMP_SPEED_MS = 5000
        const val MIN_DURATION_MS = 100

        // ??? Stock inlines this helper; the name is not recoverable. Stock passes a fixed
        // duration scale of 1f instead of the animator duration scale.
        fun timingConfig(rampSpeedMs: Int): ActiveIlluminationTimingConfig {
            val durationScale = 1f
            fun duration(ms: Int) = (ms.coerceAtLeast(MIN_DURATION_MS) * durationScale).toInt()
            fun delay(ms: Int) = (ms.coerceAtLeast(0) * durationScale).toInt()
            return ActiveIlluminationTimingConfig(
                durationScale = durationScale,
                blurRampDuration = duration(rampSpeedMs - 300),
                glowOuterDuration = duration(rampSpeedMs + 100),
                glowInnerDelay = delay(rampSpeedMs + 100),
                glowInnerDuration = duration(rampSpeedMs + 200),
                sparkleOuterDelay = delay(rampSpeedMs - 250),
                sparkleOuterDuration = duration(rampSpeedMs + 150),
                sparkleInnerDelay = delay(rampSpeedMs + 150),
                sparkleInnerDuration = duration(rampSpeedMs + 100),
            )
        }
    }
}
