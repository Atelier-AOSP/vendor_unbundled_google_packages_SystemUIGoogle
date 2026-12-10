/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.dagger

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.notification.collection.coordinator.SummarizationDecorator
import com.android.systemui.statusbar.notification.dagger.NotificationsModule
import com.android.systemui.statusbar.notification.row.NotificationRowModule
import com.android.systemui.statusbar.notification.row.NotificationUiEligibilityChecker
import com.android.systemui.statusbar.notification.stack.SectionOverlayProvider
import com.google.android.systemui.statusbar.notification.collection.coordinator.SummarizationDecoratorGoogle
import com.google.android.systemui.statusbar.notification.collection.coordinator.dagger.CoordinatorsGoogleModule
import com.google.android.systemui.statusbar.notification.row.NotificationUiEligibilityCheckerGoogleImpl
import com.google.android.systemui.statusbar.notification.stack.HighlightsSectionOverlayProviderGoogle
import dagger.Binds
import dagger.Module

/** Replaces ReferenceNotificationsModule. */
// ??? Stock's module name is stripped.
@Module(
    includes =
        [NotificationsModule::class, NotificationRowModule::class, CoordinatorsGoogleModule::class]
)
interface NotificationsGoogleModule {
    @Binds
    @SysUISingleton
    fun bindSummarizationDecorator(impl: SummarizationDecoratorGoogle): SummarizationDecorator

    @Binds
    fun bindNotificationUiEligibilityChecker(
        impl: NotificationUiEligibilityCheckerGoogleImpl
    ): NotificationUiEligibilityChecker

    @Binds
    fun bindSectionOverlayProvider(
        impl: HighlightsSectionOverlayProviderGoogle
    ): SectionOverlayProvider
}
