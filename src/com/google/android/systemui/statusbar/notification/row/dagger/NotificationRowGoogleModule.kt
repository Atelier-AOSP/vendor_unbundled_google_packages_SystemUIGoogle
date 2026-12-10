/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row.dagger

import com.android.systemui.statusbar.notification.row.AnimatedNotificationBackgroundProvider
import com.google.android.systemui.statusbar.notification.row.AnimatedNotificationBackgroundGoogleProvider
import dagger.Binds
import dagger.Module

/**
 * Fills ActivatableNotificationViewModule's optional AnimatedNotificationBackgroundProvider in
 * the ExpandableNotificationRowComponent. The module name is reconstructed.
 */
@Module
interface NotificationRowGoogleModule {
    @Binds
    fun bindAnimatedNotificationBackgroundProvider(
        impl: AnimatedNotificationBackgroundGoogleProvider
    ): AnimatedNotificationBackgroundProvider
}
