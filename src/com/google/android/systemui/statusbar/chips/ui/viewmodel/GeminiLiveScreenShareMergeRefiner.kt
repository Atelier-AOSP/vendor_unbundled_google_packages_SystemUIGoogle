/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.chips.ui.viewmodel

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.res.R
import com.android.systemui.statusbar.chips.call.ui.viewmodel.CallChipViewModel
import com.android.systemui.statusbar.chips.sharetoapp.ui.viewmodel.ShareToAppChipViewModel
import com.android.systemui.statusbar.chips.ui.model.ColorsModel
import com.android.systemui.statusbar.chips.ui.model.MultipleOngoingActivityChipsModel
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import com.android.systemui.statusbar.chips.ui.viewmodel.OngoingActivityChipsRefiner
import javax.inject.Inject

/**
 * Recolors the Gemini Live call chip, and merges it with the Gemini screen share chip into one chip
 * with a screen sharing icon.
 */
@SysUISingleton
class GeminiLiveScreenShareMergeRefiner
@Inject
constructor(@Application private val context: Context) : OngoingActivityChipsRefiner {

    private val screenSharingDecorativeIcon by lazy {
        OngoingActivityChipModel.DecorativeIcon(
            Icon.Resource(
                R.drawable.ic_present_to_all,
                ContentDescription.Resource(R.string.share_to_app_chip_accessibility_label),
            ),
            RoundedCornerShape(8.dp),
            // CP2A's chip draws the decorative icon in GM2_red_700 and white itself; r1 takes the
            // colors from the model, so pass those.
            ColorsModel.Custom(
                context.getColor(R.color.GM2_red_700),
                context.getColor(android.R.color.white),
            ),
        )
    }

    override fun transform(
        input: MultipleOngoingActivityChipsModel
    ): MultipleOngoingActivityChipsModel {
        val chips = input.active
        val geminiChip =
            chips.lastOrNull { it.isGeminiCall() || it.isGeminiScreenShareNotif() } ?: return input
        val colors =
            ColorsModel.Custom(geminiChipBackgroundColor(), context.getColor(android.R.color.white))
        val screenShareChip = chips.firstOrNull { it.isGeminiShareToAppChip() }
        if (screenShareChip == null) {
            val recolored = geminiChip.copy(colors = colors)
            return input.copy(active = chips.map { if (it == geminiChip) recolored else it })
        }
        val merged =
            geminiChip.copy(
                key = geminiChip.key + MERGED_KEY_SUFFIX,
                isImportantForPrivacy = true,
                content = OngoingActivityChipModel.Content.IconOnly,
                colors = colors,
                isHidden = false,
                decorativeIcon = screenSharingDecorativeIcon,
            )
        val merges = chips.toMutableList()
        val index = minOf(merges.indexOf(geminiChip), merges.indexOf(screenShareChip))
        merges.remove(geminiChip)
        merges.remove(screenShareChip)
        if (index < merges.size) {
            merges.add(index, merged)
        } else {
            merges.add(merged)
        }
        return input.copy(active = merges)
    }

    /** The dark theme surface container color, whatever the current theme. */
    private fun geminiChipBackgroundColor(): Int {
        val configuration = Configuration(context.resources.configuration)
        configuration.uiMode =
            (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                Configuration.UI_MODE_NIGHT_YES
        return context
            .createConfigurationContext(configuration)
            .getColor(com.android.internal.R.color.materialColorSurfaceContainer)
    }

    private fun OngoingActivityChipModel.Active.isGemini() = managingPackageName == GSA_PACKAGE

    private fun OngoingActivityChipModel.Active.isGeminiCall() =
        isGemini() && key.contains(CallChipViewModel.KEY_PREFIX)

    private fun OngoingActivityChipModel.Active.isGeminiScreenShareNotif() =
        isScreenShareNotification && isGemini() && notificationKey == key

    private fun OngoingActivityChipModel.Active.isGeminiShareToAppChip() =
        isGemini() && key == ShareToAppChipViewModel.KEY && notificationKey == null

    private companion object {
        const val GSA_PACKAGE = "com.google.android.googlequicksearchbox"
        const val MERGED_KEY_SUFFIX = "mergedScreensharing"
    }
}
