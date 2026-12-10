/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator.dagger

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.notification.collection.coordinator.NotifCoordinators
import com.android.systemui.statusbar.notification.collection.coordinator.dagger.CoordinatorsSubcomponent
import dagger.Module
import dagger.Provides

/** Replaces ReferenceCoordinatorsModule. */
@Module(subcomponents = [CoordinatorsSubcomponent::class])
object CoordinatorsGoogleModule {
    @SysUISingleton
    @JvmStatic
    @Provides
    fun notifCoordinators(factory: CoordinatorsSubcomponent.Factory): NotifCoordinators =
        factory.create().notifCoordinators
}
