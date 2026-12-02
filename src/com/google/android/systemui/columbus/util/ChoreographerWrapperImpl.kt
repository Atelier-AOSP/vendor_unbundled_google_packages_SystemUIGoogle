/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.util

import android.view.Choreographer
import javax.inject.Inject

class ChoreographerWrapperImpl @Inject constructor() {
    // R8 inlined this into its only caller, ScreenTouch, which is why stock has no members here.
    fun getInstance(): Choreographer = Choreographer.getInstance()
}
