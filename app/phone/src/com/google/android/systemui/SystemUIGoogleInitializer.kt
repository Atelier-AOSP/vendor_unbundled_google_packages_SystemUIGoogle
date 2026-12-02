/*
 * SPDX-FileCopyrightText: 2022 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui

import android.content.Context
import com.android.systemui.SystemUIInitializer
import com.android.systemui.dagger.GlobalRootComponent
import com.google.android.systemui.dagger.DaggerSysUIGoogleGlobalRootComponent

/** {@link SystemUIInitializer} that stands up Google SystemUI. */
class SystemUIGoogleInitializer(context: Context) : SystemUIInitializer(context) {
    override fun getGlobalRootComponentBuilder(): GlobalRootComponent.Builder {
        return DaggerSysUIGoogleGlobalRootComponent.builder()
    }
}
