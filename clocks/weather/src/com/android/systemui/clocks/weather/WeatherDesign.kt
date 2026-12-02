/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.weather

import com.android.systemui.clocks.ClockDesign
import com.android.systemui.clocks.ClockFace
import com.android.systemui.clocks.ClockFaceScaleInPicker
import com.android.systemui.clocks.ComposedDigitalHandLayer
import com.android.systemui.clocks.CustomFontTextStyle
import com.android.systemui.clocks.DigitalHandLayer
import com.android.systemui.clocks.RenderType
import com.android.systemui.clocks.weather.view.WeatherClockBaseViewGroup.Companion.WEATHER_TEXT_FONT
import com.android.systemui.customization.clocks.DigitalTimespec
import com.android.systemui.customization.clocks.view.DigitalAlignment
import com.android.systemui.customization.clocks.view.HorizontalAlignment
import com.android.systemui.customization.clocks.view.VerticalAlignment

val WeatherDesign =
    ClockDesign(
        id = "DIGITAL_CLOCK_WEATHER",
        name = "@string/digital_clock_weather_name",
        description = "@string/digital_clock_weather_description",
        thumbnail = "@drawable/weather_thumbnail",
        large =
            ClockFace(
                layers =
                    listOf(
                        ComposedDigitalHandLayer(
                            customizedView = "WeatherClock",
                            font = WEATHER_TEXT_FONT,
                            digitalLayers =
                                listOf(
                                    DigitalHandLayer(
                                        timespec = DigitalTimespec.TIME_FULL_FORMAT,
                                        font = WEATHER_TEXT_FONT,
                                        style =
                                            CustomFontTextStyle(
                                                lineHeight = 83.88f,
                                                borderWidth = "0dp",
                                                fontSizeScale = 0.325f,
                                            ),
                                        aodStyle =
                                            CustomFontTextStyle(
                                                borderWidth = "0dp",
                                                fillColorLight =
                                                    "@android:color/system_accent1_100",
                                                fontSizeScale = 0.325f,
                                                renderType = RenderType.CHANGE_WEIGHT,
                                            ),
                                        dateTimeFormat = "hh mm",
                                        alignment =
                                            DigitalAlignment(
                                                HorizontalAlignment.LEFT,
                                                VerticalAlignment.TOP,
                                            ),
                                    ),
                                    DigitalHandLayer(
                                        timespec = DigitalTimespec.DATE_FORMAT,
                                        font = WEATHER_TEXT_FONT,
                                        style =
                                            CustomFontTextStyle(
                                                lineHeight = 83.88f,
                                                borderWidth = "0dp",
                                                fontSizeScale = 0.325f,
                                            ),
                                        aodStyle =
                                            CustomFontTextStyle(
                                                borderWidth = "0dp",
                                                fillColorLight =
                                                    "@android:color/system_accent1_100",
                                                fontSizeScale = 0.325f,
                                                renderType = RenderType.CHANGE_WEIGHT,
                                            ),
                                        dateTimeFormat = "EEE MMM d",
                                        alignment =
                                            DigitalAlignment(
                                                HorizontalAlignment.RIGHT,
                                                VerticalAlignment.TOP,
                                            ),
                                    ),
                                ),
                        )
                    ),
                pickerScale = ClockFaceScaleInPicker(0.5f, 0.5f),
            ),
        small =
            ClockFace(
                layers =
                    listOf(
                        ComposedDigitalHandLayer(
                            customizedView = "WeatherClockSmall",
                            font = WEATHER_TEXT_FONT,
                            digitalLayers =
                                listOf(
                                    DigitalHandLayer(
                                        timespec = DigitalTimespec.TIME_FULL_FORMAT,
                                        font = WEATHER_TEXT_FONT,
                                        style =
                                            CustomFontTextStyle(
                                                borderWidth = "0dp",
                                                fontSizeScale = 0.86f,
                                            ),
                                        aodStyle =
                                            CustomFontTextStyle(
                                                borderWidth = "0dp",
                                                fillColorLight =
                                                    "@android:color/system_accent1_100",
                                                fontSizeScale = 0.86f,
                                                renderType = RenderType.CHANGE_WEIGHT,
                                            ),
                                        dateTimeFormat = "hh mm",
                                        alignment =
                                            DigitalAlignment(
                                                HorizontalAlignment.LEFT,
                                                VerticalAlignment.CENTER,
                                            ),
                                    )
                                ),
                        )
                    )
            ),
    )
