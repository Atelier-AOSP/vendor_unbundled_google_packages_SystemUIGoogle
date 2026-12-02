/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy

import android.content.ContentResolver
import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

// Stock injects this into ColumbusContentObserver.Factory but never reads it. Kept, like stock,
// for graph parity; its methods were unused and are gone from CP2A.
@SysUISingleton
class ContentResolverWrapper @Inject constructor(context: Context) {
    private val contentResolver: ContentResolver = context.contentResolver
}
