/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row.dagger

import com.android.systemui.statusbar.notification.row.AutomationNotificationBackgroundProvider
import com.google.android.systemui.statusbar.notification.row.AutomationNotificationBackgroundGoogleProvider
import dagger.Binds
import dagger.Module

/**
 * Fills ActivatableNotificationViewModule's optional AutomationNotificationBackgroundProvider in
 * the ExpandableNotificationRowComponent. The module name is reconstructed.
 */
@Module
interface NotificationRowGoogleModule {
    @Binds
    fun bindAutomationNotificationBackgroundProvider(
        impl: AutomationNotificationBackgroundGoogleProvider
    ): AutomationNotificationBackgroundProvider
}
