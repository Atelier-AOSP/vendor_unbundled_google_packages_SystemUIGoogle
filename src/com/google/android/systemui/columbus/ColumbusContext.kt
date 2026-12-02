/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus

import android.content.Context
import android.content.pm.PackageManager

class ColumbusContext(context: Context) {
    val packageManager: PackageManager = context.packageManager
}
