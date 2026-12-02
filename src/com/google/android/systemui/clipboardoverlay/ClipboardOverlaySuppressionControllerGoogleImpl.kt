/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.clipboardoverlay

import com.android.systemui.clipboardoverlay.ClipboardOverlaySuppressionControllerImpl
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class ClipboardOverlaySuppressionControllerGoogleImpl @Inject constructor() :
    ClipboardOverlaySuppressionControllerImpl()
