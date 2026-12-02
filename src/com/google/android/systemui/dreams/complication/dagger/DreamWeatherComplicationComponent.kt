/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.complication.dagger

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.android.internal.util.Preconditions
import com.android.systemui.bcsmartspace.R
import com.android.systemui.communal.util.WindowSizeUtils
import com.android.systemui.complication.ComplicationLayoutParams
import com.google.android.systemui.dreams.complication.DreamWeatherComplication.DreamWeatherViewHolder
import dagger.Module
import dagger.Provides
import dagger.Subcomponent
import javax.inject.Named
import javax.inject.Scope

@Subcomponent(modules = [DreamWeatherComplicationComponent.DreamWeatherComplicationModule::class])
@DreamWeatherComplicationComponent.DreamWeatherComplicationScope
interface DreamWeatherComplicationComponent {
    /** Scope of the weather complication. */
    @MustBeDocumented
    @Retention(AnnotationRetention.RUNTIME)
    @Scope
    annotation class DreamWeatherComplicationScope

    /** Factory that generates a component for the weather complication. */
    @Subcomponent.Factory
    interface Factory {
        fun create(): DreamWeatherComplicationComponent
    }

    /** Creates a view holder for the weather complication. */
    fun getViewHolder(): DreamWeatherViewHolder

    @Module
    interface DreamWeatherComplicationModule {
        companion object {
            const val DREAM_WEATHER_COMPLICATION_VIEW = "weather_complication_view"
            const val DREAM_WEATHER_COMPLICATION_LAYOUT_PARAMS =
                "weather_complication_layout_params"
            private const val PORTRAIT_WEIGHT = 5
            private const val LANDSCAPE_WEIGHT = 0

            @Provides
            @DreamWeatherComplicationScope
            @Named(DREAM_WEATHER_COMPLICATION_VIEW)
            fun provideComplicationView(layoutInflater: LayoutInflater): View =
                Preconditions.checkNotNull(
                    layoutInflater.inflate(
                        R.layout.weather_dream_overlay_complication,
                        /* root = */ null,
                        /* attachToRoot = */ false,
                    ),
                    "R.layout.weather_dream_overlay_complication was not properly inflated",
                )

            /** Stacks up from the bottom start corner on phones in portrait, else to the end. */
            @Provides
            @Named(DREAM_WEATHER_COMPLICATION_LAYOUT_PARAMS)
            fun provideLayoutParams(context: Context): ComplicationLayoutParams =
                if (
                    WindowSizeUtils.getWindowSizeCategory(context) ==
                        WindowSizeUtils.WindowSizeCategory.MOBILE_PORTRAIT
                ) {
                    ComplicationLayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ComplicationLayoutParams.POSITION_BOTTOM or
                            ComplicationLayoutParams.POSITION_START,
                        ComplicationLayoutParams.DIRECTION_UP,
                        PORTRAIT_WEIGHT,
                    )
                } else {
                    ComplicationLayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ComplicationLayoutParams.POSITION_BOTTOM or
                            ComplicationLayoutParams.POSITION_START,
                        ComplicationLayoutParams.DIRECTION_END,
                        LANDSCAPE_WEIGHT,
                    )
                }
        }
    }
}
