/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.desktopeffects.dialog

import android.os.UserHandle
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.android.compose.PlatformButton
import com.android.compose.PlatformTextButton
import com.android.compose.dialog.AlertDialogContent
import com.android.systemui.animation.DialogTransitionAnimator
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shade.domain.interactor.ShadeDialogContextInteractor
import com.android.systemui.statusbar.phone.ComponentSystemUIDialog
import com.android.systemui.statusbar.phone.SystemUIDialog
import com.android.systemui.statusbar.phone.SystemUIDialogFactory
import com.android.systemui.statusbar.phone.create
import com.android.systemui.statusbar.quickactions.av.shared.model.BlurLevel
import com.android.systemui.statusbar.quickactions.av.shared.model.DesktopEffectModel
import com.android.systemui.util.Assert
import com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor.DesktopEffectsTileDataInteractor
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.withContext

/** Shows the dialog that switches the individual desktop camera and microphone effects. */
@SysUISingleton
class DesktopEffectsDialogDelegate
@Inject
constructor(
    private val dialogFactory: SystemUIDialogFactory,
    private val dialogTransitionAnimator: DialogTransitionAnimator,
    private val shadeDialogContextInteractor: ShadeDialogContextInteractor,
    private val desktopEffectsTileDataInteractor: DesktopEffectsTileDataInteractor,
    @Main private val mainCoroutineContext: CoroutineContext,
) : SystemUIDialog.Delegate {
    private var currentDialog: ComponentSystemUIDialog? = null
    private var currentUserId = UserHandle.USER_NULL
    private var initialTileModel: DesktopEffectModel? = null

    override fun createDialog(): SystemUIDialog {
        currentDialog?.dismiss()
        return dialogFactory
            .create(context = shadeDialogContextInteractor.context) { DesktopEffectsDialog(it) }
            .apply {
                lifecycle.addObserver(
                    object : DefaultLifecycleObserver {
                        override fun onStop(owner: LifecycleOwner) {
                            Assert.isMainThread()
                            currentDialog = null
                        }
                    }
                )
            }
            .also { currentDialog = it }
    }

    suspend fun showDialog(userId: Int, expandable: Expandable?): SystemUIDialog {
        withContext(mainCoroutineContext) {
            currentUserId = userId
            initialTileModel = desktopEffectsTileDataInteractor.getCurrentTileModel(userId)
            if (currentDialog == null) {
                createDialog()
            }
            val controller = expandable?.dialogTransitionController()
            if (controller == null) {
                currentDialog!!.show()
            } else {
                dialogTransitionAnimator.show(currentDialog!!, controller)
            }
        }
        return currentDialog!!
    }

    @Composable
    private fun DesktopEffectsDialog(dialog: SystemUIDialog) {
        check(currentUserId != UserHandle.USER_NULL) { "currentUserId is not set." }
        var portraitRelight by remember { mutableStateOf(initialTileModel!!.portraitRelight) }
        var faceRetouch by remember { mutableStateOf(initialTileModel!!.faceRetouch) }
        var studioMic by remember { mutableStateOf(initialTileModel!!.studioMic) }
        var blurLevel by remember { mutableStateOf(initialTileModel!!.blurLevel) }
        var cameraFraming by remember { mutableStateOf(initialTileModel!!.cameraFraming) }

        AlertDialogContent(
            title = { Text(stringResource(R.string.qs_desktop_effects_dialog_title)) },
            content = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SwitchRow(R.string.qs_desktop_effects_portrait_relight_label, portraitRelight) {
                        portraitRelight = it
                    }
                    SwitchRow(R.string.qs_desktop_effects_face_retouch_label, faceRetouch) {
                        faceRetouch = it
                    }
                    SwitchRow(R.string.qs_desktop_effects_camera_framing_label, cameraFraming) {
                        cameraFraming = it
                    }
                    SwitchRow(R.string.qs_desktop_effects_studio_mic_label, studioMic) {
                        studioMic = it
                    }
                    SelectorRow(
                        label = R.string.qs_desktop_effects_background_label,
                        options = listOf(BlurLevel.OFF, BlurLevel.LIGHT, BlurLevel.FULL),
                        selected = blurLevel,
                        onSelected = { blurLevel = it },
                        optionLabel = {
                            when (it) {
                                BlurLevel.OFF -> R.string.qs_desktop_effects_background_off_option
                                BlurLevel.LIGHT ->
                                    R.string.qs_desktop_effects_background_light_blur_option
                                BlurLevel.FULL ->
                                    R.string.qs_desktop_effects_background_full_blur_option
                            }
                        },
                    )
                }
            },
            positiveButton = {
                PlatformButton(onClick = { dialog.dismiss() }) {
                    Text(stringResource(R.string.qs_desktop_effects_dialog_done_button))
                }
            },
        )

        LaunchedEffect(portraitRelight, faceRetouch, blurLevel, cameraFraming) {
            desktopEffectsTileDataInteractor.setCameraEffects(
                currentUserId,
                DesktopEffectModel(
                    portraitRelight = portraitRelight,
                    faceRetouch = faceRetouch,
                    studioMic = studioMic,
                    blurLevel = blurLevel,
                    cameraFraming = cameraFraming,
                ),
            )
        }
        LaunchedEffect(studioMic) {
            desktopEffectsTileDataInteractor.setStudioMic(currentUserId, studioMic)
        }
    }

    @Composable
    private fun SwitchRow(
        @StringRes label: Int,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }

    @Composable
    private fun <T> SelectorRow(
        @StringRes label: Int,
        options: List<T>,
        selected: T,
        onSelected: (T) -> Unit,
        optionLabel: (T) -> Int,
    ) {
        var expanded by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            Box {
                PlatformTextButton(onClick = { expanded = true }) {
                    Text(stringResource(optionLabel(selected)))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(optionLabel(option))) },
                            onClick = {
                                onSelected(option)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}
