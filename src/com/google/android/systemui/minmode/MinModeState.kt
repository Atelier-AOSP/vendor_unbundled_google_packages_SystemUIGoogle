/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

data class MinModeState(
    val minModeOn: Boolean = false,
    val minModeForceExit: Boolean = false,
    val minModeActivity: String = "",
    val minModePackage: String = "",
    val mainActivity: String = "",
    val mainPackage: String = "",
)
