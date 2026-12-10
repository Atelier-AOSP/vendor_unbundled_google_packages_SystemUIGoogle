/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.data.repository

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.systemui.dagger.SysUISingleton
import com.google.android.systemui.contextualcursor.shared.model.IconStatus
import javax.inject.Inject

/** Holds the contextual cursor status icon state reported to ContextualCursorService. */
@SysUISingleton
class IconStatusRepository @Inject constructor() {
    var iconStatus by mutableStateOf(IconStatus.INACTIVE)
}
