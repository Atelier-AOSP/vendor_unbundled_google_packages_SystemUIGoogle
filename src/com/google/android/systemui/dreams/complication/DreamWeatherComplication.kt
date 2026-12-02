/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.complication

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.os.Parcelable
import android.view.View
import android.view.ViewGroup
import com.android.internal.logging.UiEventLogger
import com.android.systemui.complication.Complication
import com.android.systemui.complication.ComplicationLayoutParams
import com.android.systemui.complication.ComplicationViewModel
import com.android.systemui.complication.DreamOverlayUiEvent
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.dagger.qualifiers.SystemUser
import com.android.systemui.dreams.DreamOverlayStateController
import com.android.systemui.dreams.domain.interactor.DreamOverlayInteractor
import com.android.systemui.dreams.smartspace.DreamSmartspaceController
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.flags.Flags
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.shared.condition.Monitor
import com.android.systemui.util.concurrency.DelayableExecutor
import com.android.systemui.util.condition.ConditionalCoreStartable
import com.google.android.systemui.dreams.complication.dagger.DreamWeatherComplicationComponent
import com.google.android.systemui.dreams.complication.dagger.DreamWeatherComplicationComponent.DreamWeatherComplicationModule.Companion.DREAM_WEATHER_COMPLICATION_LAYOUT_PARAMS
import com.google.android.systemui.dreams.complication.dagger.DreamWeatherComplicationComponent.DreamWeatherComplicationModule.Companion.DREAM_WEATHER_COMPLICATION_VIEW
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The weather shown on the dream overlay, from the smartspace weather plugin. */
class DreamWeatherComplication
@Inject
constructor(private val componentFactory: DreamWeatherComplicationComponent.Factory) :
    Complication {

    override fun createView(model: ComplicationViewModel): Complication.ViewHolder =
        componentFactory.create().getViewHolder()

    override fun getRequiredTypeAvailability(): Int = Complication.COMPLICATION_TYPE_WEATHER

    /** Builds the weather view once and logs taps on it. */
    class DreamWeatherViewHolder
    @Inject
    constructor(
        private val context: Context,
        private val smartSpaceController: DreamSmartspaceController,
        @Named(DREAM_WEATHER_COMPLICATION_VIEW) private val weatherView: View,
        @Named(DREAM_WEATHER_COMPLICATION_LAYOUT_PARAMS)
        private val layoutParamsProvider: Provider<ComplicationLayoutParams>,
        private val uiEventLogger: UiEventLogger,
    ) : Complication.ViewHolder {

        private var view: DreamWeatherComplicationContainerView? = null

        override fun getView(): View =
            view
                ?: DreamWeatherComplicationContainerView(context).also { container ->
                    container.addView(
                        smartSpaceController.buildAndConnectWeatherView(container, weatherView),
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ),
                    )
                    container.interceptedOnClickListener = View.OnClickListener {
                        uiEventLogger.log(DreamOverlayUiEvent.DREAM_WEATHER_TAPPED)
                    }
                    view = container
                }

        override fun getLayoutParams(): ComplicationLayoutParams = layoutParamsProvider.get()
    }

    /** Adds the complication while the weather plugin has a weather target. */
    class Registrant
    @Inject
    constructor(
        private val dreamOverlayInteractor: DreamOverlayInteractor,
        private val dreamOverlayStateController: DreamOverlayStateController,
        private val complication: DreamWeatherComplication,
        private val smartSpaceController: DreamSmartspaceController,
        @Main private val delayableExecutor: DelayableExecutor,
        @SystemUser monitor: Monitor,
        private val featureFlags: FeatureFlags,
        @Background private val backgroundScope: CoroutineScope,
        @Main private val executor: Executor,
    ) : ConditionalCoreStartable(monitor) {

        private var cancelRemoveComplicationCallback: Runnable? = null

        private val smartspaceListener =
            BcSmartspaceDataPlugin.SmartspaceTargetListener { targets ->
                cancelRemoveComplicationCallback?.run()
                cancelRemoveComplicationCallback = null
                var hasWeather = false
                for (target: Parcelable in targets) {
                    if (
                        target is SmartspaceTarget &&
                            target.featureType == SmartspaceTarget.FEATURE_WEATHER
                    ) {
                        dreamOverlayStateController.addComplication(complication)
                        hasWeather = true
                    }
                }
                if (!hasWeather) {
                    // Debounce removal so a brief gap in the targets doesn't flicker the view.
                    cancelRemoveComplicationCallback =
                        delayableExecutor.executeDelayed(
                            {
                                dreamOverlayStateController.removeComplication(complication)
                                cancelRemoveComplicationCallback = null
                            },
                            REMOVE_COMPLICATION_DELAY_MS,
                        )
                }
            }

        override fun onStart() {
            if (!featureFlags.isEnabled(Flags.SHOW_WEATHER_COMPLICATION_ON_DREAM_OVERLAY)) {
                return
            }
            backgroundScope.launch {
                dreamOverlayInteractor.availableComplicationTypes.collect { types ->
                    executor.execute { onAvailableComplicationTypesChanged(types) }
                }
            }
        }

        private fun onAvailableComplicationTypesChanged(types: Int) {
            if (
                types and Complication.COMPLICATION_TYPE_WEATHER ==
                    Complication.COMPLICATION_TYPE_WEATHER
            ) {
                smartSpaceController.addListenerForWeatherPlugin(smartspaceListener)
            } else {
                dreamOverlayStateController.removeComplication(complication)
                smartSpaceController.removeListenerForWeatherPlugin(smartspaceListener)
            }
        }

        private companion object {
            const val REMOVE_COMPLICATION_DELAY_MS = 1000L
        }
    }
}
