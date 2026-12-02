/*
 * SPDX-FileCopyrightText: 2023 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui

import android.content.Context
import com.android.systemui.SystemUIAppComponentFactoryBase

class SystemUIGoogleAppComponentFactory : SystemUIAppComponentFactoryBase() {
    override fun createSystemUIInitializer(context: Context) = SystemUIGoogleInitializer(context)
}
