/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.compose

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationTimingConfig
import kotlin.math.max
import kotlinx.coroutines.flow.collectLatest

/** Eased progress of each part of the active illumination animation, from 0 to 1. */
data class ActiveIlluminationProgress(
    val glowAlpha: Float,
    val glowOuter: Float,
    val sparkleOuter: Float,
    val glowInner: Float,
    val sparkleInner: Float,
    /** Blur radius in px. */
    val blur: Float,
    val elapsedTimeSeconds: Float,
)

/**
 * Drives [ActiveIlluminationProgress] on every frame: the in animation plays while [isAnimating]
 * returns `true`, and the out animation once it returns `false`.
 *
 * @return A provider of the current progress, to be read at draw time.
 */
@Composable
fun rememberActiveIlluminationProgress(
    isAnimating: () -> Boolean,
    timingConfig: ActiveIlluminationTimingConfig,
    onAnimationFinished: () -> Unit,
): () -> ActiveIlluminationProgress {
    var progressState by remember {
        mutableStateOf(
            ActiveIlluminationProgress(
                glowAlpha = 0f,
                glowOuter = 0f,
                sparkleOuter = 0f,
                glowInner = 0f,
                sparkleInner = 0f,
                blur = timingConfig.blurStartRadius,
                elapsedTimeSeconds = 0f,
            )
        )
    }
    var animStartNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        snapshotFlow { isAnimating() }
            .collectLatest { animating ->
                val startNanos = withFrameNanos { it }
                if (animating) {
                    animStartNanos = startNanos
                    while (true) {
                        withFrameNanos { frameTimeNanos ->
                            progressState =
                                calculateInProgress(
                                    (frameTimeNanos - animStartNanos) / NANOS_PER_MILLI,
                                    timingConfig,
                                )
                        }
                    }
                } else {
                    // Plays out from wherever the in animation got to.
                    val inStartNanos = if (animStartNanos != 0L) animStartNanos else startNanos
                    var finished = false
                    while (!finished) {
                        withFrameNanos { frameTimeNanos ->
                            val (progress, isFinished) =
                                calculateOutProgress(
                                    (frameTimeNanos - inStartNanos) / NANOS_PER_MILLI,
                                    (frameTimeNanos - startNanos) / NANOS_PER_MILLI,
                                    timingConfig,
                                )
                            progressState = progress
                            finished = isFinished
                        }
                    }
                    onAnimationFinished()
                }
            }
    }

    return { progressState }
}

internal fun calculateInProgress(
    elapsedMs: Long,
    timingConfig: ActiveIlluminationTimingConfig,
): ActiveIlluminationProgress {
    with(timingConfig) {
        // Starts the inner ring earlier the larger the blur gets, by at most half its duration.
        val leadFraction = (blurEndRadius / (2f * blurEndRadius + 1350f)).coerceIn(0f, 0.5f)
        val glowInnerLead = (glowInnerDuration * leadFraction).toInt()
        val adjustedGlowInnerDelay = (glowInnerDelay - glowInnerLead).coerceAtLeast(0)
        val blurProgress = calculateProgress(elapsedMs, 0, blurRampDuration, blurRampEasing)
        val blur = blurStartRadius + (blurEndRadius - blurStartRadius) * blurProgress
        return ActiveIlluminationProgress(
            glowAlpha = calculateProgress(elapsedMs, 0, alphaInDuration, alphaInEasing),
            glowOuter =
                calculateProgress(elapsedMs, glowOuterDelay, glowOuterDuration, glowOuterEasing),
            sparkleOuter =
                calculateProgress(
                    elapsedMs,
                    sparkleOuterDelay,
                    sparkleOuterDuration,
                    sparkleOuterEasing,
                ),
            glowInner =
                calculateProgress(
                    elapsedMs,
                    adjustedGlowInnerDelay,
                    glowInnerDuration,
                    glowInnerEasing,
                ),
            sparkleInner =
                calculateProgress(
                    elapsedMs,
                    sparkleInnerDelay,
                    sparkleInnerDuration,
                    sparkleInnerEasing,
                ),
            blur = blur,
            elapsedTimeSeconds = elapsedMs / 1000f,
        )
    }
}

internal fun calculateOutProgress(
    elapsedMs: Long,
    timingConfig: ActiveIlluminationTimingConfig,
): Pair<ActiveIlluminationProgress, Boolean> =
    calculateOutProgress(elapsedMs, elapsedMs, timingConfig)

/**
 * @param inElapsedMs Time since the in animation started.
 * @param outElapsedMs Time since the out animation started.
 * @return The progress, and whether the out animation is finished.
 */
internal fun calculateOutProgress(
    inElapsedMs: Long,
    outElapsedMs: Long,
    timingConfig: ActiveIlluminationTimingConfig,
): Pair<ActiveIlluminationProgress, Boolean> {
    val inProgress = calculateInProgress(inElapsedMs, timingConfig)
    // The inner rings keep growing until they erase the glow and the sparkles.
    val glowInnerOut =
        calculateProgress(
            outElapsedMs,
            0,
            timingConfig.glowInnerDuration,
            timingConfig.glowInnerEasing,
        )
    val sparkleInnerOut =
        calculateProgress(
            outElapsedMs,
            0,
            timingConfig.sparkleInnerDuration,
            timingConfig.sparkleInnerEasing,
        )
    val glowInner = max(inProgress.glowInner, glowInnerOut)
    val sparkleInner = max(inProgress.sparkleInner, sparkleInnerOut)
    val isFinished = glowInner >= 1f && sparkleInner >= 1f
    return ActiveIlluminationProgress(
        glowAlpha = inProgress.glowAlpha,
        glowOuter = inProgress.glowOuter,
        sparkleOuter = inProgress.sparkleOuter,
        glowInner = glowInner,
        sparkleInner = sparkleInner,
        blur = inProgress.blur,
        elapsedTimeSeconds = inElapsedMs / 1000f,
    ) to isFinished
}

internal fun calculateProgress(
    elapsedMs: Long,
    delayMs: Int,
    durationMs: Int,
    easing: Easing,
): Float {
    if (elapsedMs < delayMs) return 0f
    if (durationMs <= 0) return 1f
    return easing.transform(((elapsedMs - delayMs).toFloat() / durationMs).coerceIn(0f, 1f))
}

private const val NANOS_PER_MILLI = 1_000_000L
