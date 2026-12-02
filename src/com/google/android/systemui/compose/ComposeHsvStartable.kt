/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.compose

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class ComposeHsvStartable @Inject constructor() : CoreStartable {
    // Empty in stock too.
    override fun start() {}
}
