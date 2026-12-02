/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

import android.app.ActivityTaskManager
import android.content.Context
import android.os.PowerManager
import android.view.IWindowManager
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.minmode.MinModeManager
import com.android.systemui.minmode.MinModeManagerImpl
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.res.R
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.statusbar.notification.domain.interactor.HeadsUpNotificationInteractor
import com.android.systemui.statusbar.notification.headsup.HeadsUpManager
import com.android.wm.shell.bubbles.Bubbles
import dagger.Lazy
import dagger.Module
import dagger.Provides
import java.util.Optional
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope

/** Replaces the AOSP minmode binding: the Google observer when the device enables minmode. */
@Module
object MinModeModule {
    @Provides
    @SysUISingleton
    fun provideMinModeManager(
        context: Context,
        powerInteractor: PowerInteractor,
        @Application coroutineScope: CoroutineScope,
        minModeStateDataSource: MinModeStateDataSource,
        activityTaskManager: ActivityTaskManager,
        powerManager: PowerManager,
        windowManager: IWindowManager,
        shadeInteractor: Lazy<ShadeInteractor>,
        headsUpManager: Lazy<HeadsUpManager>,
        // Unused, as in stock.
        headsUpNotificationInteractor: Lazy<HeadsUpNotificationInteractor>,
        bubbles: Optional<Bubbles>,
        minModeManagerImpl: Provider<MinModeManagerImpl>,
    ): Optional<MinModeManager> =
        if (context.resources.getBoolean(R.bool.config_minmode_enabled)) {
            Optional.of(
                MinModeObserver(
                    context,
                    powerInteractor,
                    coroutineScope,
                    minModeStateDataSource,
                    activityTaskManager,
                    powerManager,
                    windowManager,
                    shadeInteractor,
                    headsUpManager,
                    bubbles,
                )
            )
        } else {
            Optional.of(minModeManagerImpl.get())
        }
}
