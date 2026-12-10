/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.ui.dialog

import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.android.compose.PlatformOutlinedButton
import com.android.compose.theme.PlatformTheme
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.statusbar.phone.DialogDelegate
import com.android.systemui.statusbar.phone.SystemUIBottomSheetDialog
import com.android.systemui.statusbar.policy.ConfigurationController
import com.android.systemui.statusbar.policy.onConfigChanged
import com.google.android.systemui.res.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Bottom sheet content of the Extreme Charging Mode introduction. */
class BatteryChargingIntroDelegate
@AssistedInject
constructor(
    @Assisted("onConfirm") private val onConfirm: () -> Unit,
    @Assisted("onCancel") private val onCancel: () -> Unit,
    @Assisted("onLearnMore") private val onLearnMore: () -> Unit,
) : DialogDelegate<Dialog> {

    override fun onCreate(dialog: Dialog, savedInstanceState: Bundle?) {
        val composeView =
            ComposeView(dialog.context).apply {
                setContent {
                    PlatformTheme {
                        BatteryChargingIntroContent(
                            onConfirm = {
                                onConfirm()
                                dialog.dismiss()
                            },
                            onCancel = {
                                onCancel()
                                dialog.dismiss()
                            },
                            onLearnMore = {
                                onLearnMore()
                                dialog.dismiss()
                            },
                        )
                    }
                }
            }
        dialog.setContentView(composeView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
    }

    @Composable
    private fun BatteryChargingIntroContent(
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
        onLearnMore: () -> Unit,
    ) {
        Surface(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.9f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.battery_charging_intro_dialog_title),
                    modifier = Modifier.padding(bottom = 16.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.battery_charging_intro_dialog_header),
                    modifier = Modifier.padding(bottom = 24.dp).padding(horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Image(
                    painter = painterResource(R.drawable.battery_charging_intro_illustration),
                    contentDescription = null,
                    modifier = Modifier.size(412.dp, 300.dp).padding(bottom = 20.dp),
                )
                Text(
                    text = stringResource(R.string.battery_charging_intro_dialog_description),
                    modifier = Modifier.padding(horizontal = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.battery_charging_intro_dialog_learn_more),
                    modifier =
                        Modifier.minimumInteractiveComponentSize()
                            .padding(bottom = 24.dp)
                            .padding(horizontal = 8.dp)
                            .clickable { onLearnMore() },
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                        ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformOutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Text(stringResource(R.string.battery_charging_intro_dialog_cancel))
                    }
                    Button(onClick = onConfirm, modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(stringResource(R.string.battery_charging_intro_dialog_confirm))
                    }
                }
            }
        }
    }

    // ??? The assisted factory was merged into the Dagger component; name and method are assumed.
    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("onConfirm") onConfirm: () -> Unit,
            @Assisted("onCancel") onCancel: () -> Unit,
            @Assisted("onLearnMore") onLearnMore: () -> Unit,
        ): BatteryChargingIntroDelegate
    }

    /** Fills the width in portrait and 60% of the display width in landscape. */
    class BatteryChargingWindowLayout
    @Inject
    constructor(
        @Application private val context: Context,
        private val configurationController: ConfigurationController,
    ) : SystemUIBottomSheetDialog.WindowLayout {
        override fun calculate(): Flow<SystemUIBottomSheetDialog.WindowLayout.Layout> =
            configurationController.onConfigChanged
                .onStart { emit(context.resources.configuration) }
                .map { configuration ->
                    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        SystemUIBottomSheetDialog.WindowLayout.Layout(
                            (context.resources.displayMetrics.widthPixels * LANDSCAPE_WIDTH_RATIO)
                                .toInt(),
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    } else {
                        SystemUIBottomSheetDialog.WindowLayout.Layout(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                    }
                }

        private companion object {
            const val LANDSCAPE_WIDTH_RATIO = 0.6f
        }
    }
}
