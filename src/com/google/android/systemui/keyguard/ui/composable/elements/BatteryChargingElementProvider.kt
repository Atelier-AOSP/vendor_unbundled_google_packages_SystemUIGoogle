/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.composable.elements

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.viewinterop.AndroidView
import com.android.compose.animation.scene.ElementContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.ui.viewmodel.KeyguardRootViewModel
import com.android.systemui.keyguard.ui.viewmodel.KeyguardTouchHandlingViewModel
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.res.R as AR
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.VibratorHelper
import com.google.android.systemui.keyguard.ui.binder.KeyguardBatteryChargingSettingsViewBinder
import com.google.android.systemui.keyguard.ui.viewmodel.KeyguardBatteryChargingMenuViewModel
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import javax.inject.Inject
import kotlinx.coroutines.DisposableHandle

/** Lock screen element hosting the Extreme Charging popup button. */
@SysUISingleton
class BatteryChargingElementProvider
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    private val viewModel: KeyguardBatteryChargingMenuViewModel,
    private val touchHandlingViewModelFactory: KeyguardTouchHandlingViewModel.Factory,
    private val rootViewModel: KeyguardRootViewModel,
    private val vibratorHelper: VibratorHelper,
    private val batteryChargingInteractor: BatteryChargingInteractor,
) : LockscreenElementProvider {

    override val elements: List<LockscreenElement> by lazy { listOf(BatteryChargingElement()) }

    @Composable
    fun BatteryChargingButton(modifier: Modifier = Modifier) {
        val (disposableHandle, setDisposableHandle) =
            remember { mutableStateOf<DisposableHandle?>(null) }
        AndroidView(
            factory = { context ->
                val view =
                    LayoutInflater.from(context)
                        .inflate(AR.layout.keyguard_settings_popup_menu, null)
                        .apply {
                            visibility = View.GONE
                            alpha = 0f
                        }
                setDisposableHandle(
                    KeyguardBatteryChargingSettingsViewBinder.bind(
                        view = view,
                        viewModel = viewModel,
                        touchHandlingViewModelFactory = touchHandlingViewModelFactory,
                        rootViewModel = rootViewModel,
                        vibratorHelper = vibratorHelper,
                        batteryChargingInteractor = batteryChargingInteractor,
                    )
                )
                view
            },
            modifier =
                modifier
                    .padding(
                        bottom = dimensionResource(AR.dimen.keyguard_affordance_vertical_offset)
                    )
                    .padding(
                        horizontal =
                            dimensionResource(AR.dimen.keyguard_affordance_horizontal_offset)
                    ),
            onRelease = { disposableHandle?.dispose() },
        )
    }

    inner class BatteryChargingElement : LockscreenElement {
        override val context: Context = this@BatteryChargingElementProvider.context
        override val key: ElementKey = LockscreenElementKeys.BatteryChargingButton
        override val source: ElementSource = ElementSource.VENDOR

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            BatteryChargingButton()
        }
    }
}
