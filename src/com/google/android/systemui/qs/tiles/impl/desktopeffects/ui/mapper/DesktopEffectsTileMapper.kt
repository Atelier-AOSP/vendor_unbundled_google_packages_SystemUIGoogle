/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.desktopeffects.ui.mapper

import android.content.res.Resources
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileState
import com.android.systemui.qs.tiles.base.ui.model.QSTileDataToStateMapper
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.quickactions.av.shared.model.BlurLevel
import com.android.systemui.statusbar.quickactions.av.shared.model.DesktopEffectModel
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Maps [DesktopEffectModel] to [QSTileState]. */
class DesktopEffectsTileMapper
@Inject
constructor(
    @ShadeDisplayAware private val resources: Resources,
    private val theme: Resources.Theme,
) : QSTileDataToStateMapper<DesktopEffectModel> {

    override fun map(config: QSTileConfig, data: DesktopEffectModel): QSTileState =
        QSTileState.build(resources, theme, config.uiConfig) {
            label = resources.getString(R.string.qs_desktop_effects_label)
            contentDescription = label
            activationState =
                if (
                    data.portraitRelight ||
                        data.faceRetouch ||
                        data.cameraFraming ||
                        data.studioMic ||
                        data.blurLevel != BlurLevel.OFF
                ) {
                    QSTileState.ActivationState.ACTIVE
                } else {
                    QSTileState.ActivationState.INACTIVE
                }
            supportedActions = setOf(QSTileState.UserAction.CLICK)
        }
}
