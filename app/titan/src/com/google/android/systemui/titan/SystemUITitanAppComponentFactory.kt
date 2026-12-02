/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.titan

import android.content.Context
import com.android.systemui.SystemUIAppComponentFactoryBase

class SystemUITitanAppComponentFactory : SystemUIAppComponentFactoryBase() {
    override fun createSystemUIInitializer(context: Context) = SystemUITitanInitializer(context)
}
