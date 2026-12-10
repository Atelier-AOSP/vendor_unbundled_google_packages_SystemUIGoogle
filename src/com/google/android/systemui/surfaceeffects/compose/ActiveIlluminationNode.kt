/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.compose

import androidx.annotation.VisibleForTesting
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationShader
import com.google.android.systemui.surfaceeffects.core.activeillumination.ActiveIlluminationShaderConfig

/** [DrawModifierNode] that draws [ActiveIlluminationShader] over the whole node. */
class ActiveIlluminationNode(
    var config: ActiveIlluminationShaderConfig,
    var progressProvider: () -> ActiveIlluminationProgress,
) : DrawModifierNode, Modifier.Node() {
    @VisibleForTesting val runtimeShader = ActiveIlluminationShader()
    private val shaderBrush = ShaderBrush(runtimeShader)

    override fun ContentDrawScope.draw() {
        runtimeShader.setUniforms(config, progressProvider(), density, size)
        drawRect(brush = shaderBrush)
    }
}
