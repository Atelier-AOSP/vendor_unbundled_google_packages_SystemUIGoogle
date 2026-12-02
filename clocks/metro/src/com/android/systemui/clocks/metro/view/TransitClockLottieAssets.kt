/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.metro.view

import com.airbnb.lottie.LottieDrawable
import com.airbnb.lottie.RenderMode
import com.android.systemui.clocks.AssetLoader

class TransitClockLottieAssets {
    private var numbers: List<LottieDrawable> = emptyList()
    private var colon: LottieDrawable? = null

    fun getNumbersList(assets: AssetLoader, paths: List<String>): List<LottieDrawable> {
        if (numbers.isEmpty()) {
            numbers = List(10) { LottieDrawable() }
            paths.forEachIndexed { i, path ->
                numbers[i].setComposition(readLottieComposition(assets, path))
                numbers[i].renderMode = RenderMode.HARDWARE
            }
        }
        return numbers
    }

    fun getColon(assets: AssetLoader, path: String): LottieDrawable {
        return colon
            ?: LottieDrawable()
                .apply { setComposition(readLottieComposition(assets, path)) }
                .also { colon = it }
    }
}
