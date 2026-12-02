/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.clipboardoverlay

import com.android.systemui.clipboardoverlay.ClipboardIndicationProviderImpl
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class ClipboardIndicationProviderGoogleImpl @Inject constructor() :
    ClipboardIndicationProviderImpl()
