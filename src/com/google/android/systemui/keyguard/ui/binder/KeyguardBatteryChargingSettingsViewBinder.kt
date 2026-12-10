/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.binder

import android.graphics.Rect
import android.util.TypedValue
import android.view.View
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.systemui.common.ui.binder.IconViewBinder
import com.android.systemui.common.ui.binder.TextViewBinder
import com.android.systemui.keyguard.ui.viewmodel.KeyguardRootViewModel
import com.android.systemui.keyguard.ui.viewmodel.KeyguardTouchHandlingViewModel
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.res.R as AR
import com.android.systemui.statusbar.VibratorHelper
import com.google.android.systemui.keyguard.ui.viewmodel.KeyguardBatteryChargingMenuViewModel
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor.BatteryChargingTriggerSource
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull

/** Binds the lock screen popup menu view to [KeyguardBatteryChargingMenuViewModel]. */
object KeyguardBatteryChargingSettingsViewBinder {
    fun bind(
        view: View,
        viewModel: KeyguardBatteryChargingMenuViewModel,
        touchHandlingViewModelFactory: KeyguardTouchHandlingViewModel.Factory,
        rootViewModel: KeyguardRootViewModel?,
        // Unused, as in stock: the vibration on show is folded away with the MSDL flag.
        vibratorHelper: VibratorHelper,
        batteryChargingInteractor: BatteryChargingInteractor,
    ): DisposableHandle {
        val disposableHandle = view.repeatWhenAttached {
            val touchHandlingViewModel: KeyguardTouchHandlingViewModel by lazy {
                touchHandlingViewModelFactory.create()
            }

            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.isVisible.distinctUntilChanged().collect { isVisible ->
                        view.animateVisibility(visible = isVisible)
                        if (isVisible) {
                            IconViewBinder.bind(
                                icon = viewModel.icon,
                                view = view.requireViewById(AR.id.icon),
                            )
                            TextViewBinder.bind(
                                view = view.requireViewById(AR.id.text),
                                viewModel = viewModel.text,
                            )
                            view.setOnClickListener { viewModel.onMenuClicked() }
                            view
                                .requireViewById<View>(AR.id.text)
                                .sendAccessibilityEvent(TYPE_VIEW_FOCUSED)
                        }
                    }
                }

                launch {
                    viewModel.shouldEnableCharging
                        .filter { it }
                        .collect {
                            batteryChargingInteractor.setBodegaEnabled(
                                true,
                                BatteryChargingTriggerSource.LOCKSCREEN,
                            )
                            viewModel.onChargingEnabled()
                        }
                }

                launch {
                    rootViewModel?.lastRootViewTapPosition?.filterNotNull()?.collect { point ->
                        if (view.isVisible) {
                            val hitRect = Rect()
                            view.getHitRect(hitRect)
                            if (!hitRect.contains(point.x, point.y)) {
                                touchHandlingViewModel.onTouchedOutside()
                            }
                        }
                    }
                }

                launch {
                    viewModel.textSize.collect { textSize ->
                        val textView: TextView = view.requireViewById(AR.id.text)
                        textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize.toFloat())
                    }
                }
            }
        }
        return disposableHandle
    }

    private fun View.animateVisibility(visible: Boolean) {
        animate()
            .withStartAction {
                if (visible) {
                    alpha = 0f
                    isVisible = true
                }
            }
            .alpha(if (visible) 1f else 0f)
            .withEndAction {
                if (!visible) {
                    isVisible = false
                }
            }
            .start()
    }
}
