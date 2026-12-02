/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.calligraphy

import com.android.systemui.clocks.BaseClockProvider
import com.android.systemui.plugins.annotations.Requires
import com.android.systemui.plugins.keyguard.ui.clocks.ClockProviderPlugin

@Requires(target = ClockProviderPlugin::class, version = ClockProviderPlugin.VERSION)
class CalligraphyClockProvider : BaseClockProvider(listOf(CalligraphyDesign))
