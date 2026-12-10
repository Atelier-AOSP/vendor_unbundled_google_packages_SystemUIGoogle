/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell.dagger

import android.content.Context
import android.provider.Settings
import android.view.LayoutInflater
import com.google.android.systemui.communal.dock.callbacks.mediashell.MediaShellInfo
import com.google.android.systemui.communal.dock.callbacks.mediashell.MediaShellStatusBarView
import com.google.android.systemui.communal.dock.dagger.DockModule
import com.google.android.systemui.res.R
import dagger.Module
import dagger.Provides
import javax.inject.Named

/** The device name and the dream status bar view that show the media shell cast name. */
@Module
interface MediaShellModule {
    companion object {
        @Provides
        @Named(DockModule.DEVICE_NAME)
        fun providesDeviceName(context: Context): String =
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)

        @Provides
        @Named(DockModule.STATUS_BAR_ITEM_VIEW)
        fun providesStatusBarItemView(
            layoutInflater: LayoutInflater,
            mediaShellInfo: MediaShellInfo,
        ): MediaShellStatusBarView =
            (layoutInflater.inflate(R.layout.media_shell_status_bar_item, null)
                    as MediaShellStatusBarView)
                .apply { setMediaShellInfo(mediaShellInfo) }
    }
}
