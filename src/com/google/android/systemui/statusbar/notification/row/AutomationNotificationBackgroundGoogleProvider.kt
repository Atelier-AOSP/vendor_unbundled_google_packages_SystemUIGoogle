/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row

import android.content.Context
import com.android.systemui.statusbar.notification.row.AutomationNotificationBackground
import com.android.systemui.statusbar.notification.row.AutomationNotificationBackgroundProvider
import javax.inject.Inject

class AutomationNotificationBackgroundGoogleProvider @Inject constructor() :
    AutomationNotificationBackgroundProvider {

    // ??? Stock CP2A keeps only this class and its Optional binding: android.app.Flags
    // .enableAutomationNotificationUi() is off there, so R8 removed get(), the provider interface
    // and whatever background view it created. Returning null leaves the row without an
    // automation background, which is what stock shows.
    override fun get(sysUiContext: Context): AutomationNotificationBackground? = null
}
