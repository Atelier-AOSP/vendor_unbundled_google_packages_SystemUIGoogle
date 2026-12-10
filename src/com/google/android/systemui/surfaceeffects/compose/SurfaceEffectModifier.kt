/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationShaderConfig
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationTimingConfig

/**
 * Draws the active illumination glow over the modified Composable.
 *
 * @param config The shader parameters: color, maximum alpha and origin.
 * @param timingConfig The durations, delays and easings of the animation.
 * @param isAnimating Plays the animation in while it returns `true`, and out once it returns
 *   `false`.
 * @param onAnimationFinished Invoked when the out animation is finished.
 */
@Composable
fun Modifier.activeIlluminationEffect(
    config: ActiveIlluminationShaderConfig,
    timingConfig: ActiveIlluminationTimingConfig,
    isAnimating: () -> Boolean,
    onAnimationFinished: () -> Unit,
): Modifier {
    val progressProvider =
        rememberActiveIlluminationProgress(isAnimating, timingConfig, onAnimationFinished)
    return this then ActiveIlluminationNodeElement(config, progressProvider)
}

private data class ActiveIlluminationNodeElement(
    val config: ActiveIlluminationShaderConfig,
    val progressProvider: () -> ActiveIlluminationProgress,
) : ModifierNodeElement<ActiveIlluminationNode>() {
    override fun create() = ActiveIlluminationNode(config, progressProvider)

    override fun update(node: ActiveIlluminationNode) {
        node.config = config
        node.progressProvider = progressProvider
    }
}
