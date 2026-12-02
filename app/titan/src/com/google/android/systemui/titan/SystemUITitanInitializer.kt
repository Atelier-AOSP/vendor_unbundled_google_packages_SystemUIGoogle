/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.titan

import android.content.Context
import com.android.systemui.SystemUIInitializer
import com.android.systemui.dagger.GlobalRootComponent

/** [SystemUIInitializer] that stands up Google SystemUI on tablets. */
class SystemUITitanInitializer(context: Context) : SystemUIInitializer(context) {
    override fun getGlobalRootComponentBuilder(): GlobalRootComponent.Builder =
        DaggerTitanGlobalRootComponent.builder()
}
