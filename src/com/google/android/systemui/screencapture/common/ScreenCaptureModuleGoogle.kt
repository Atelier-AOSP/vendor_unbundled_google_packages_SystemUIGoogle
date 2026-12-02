/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screencapture.common

import android.app.Activity
import com.android.systemui.CoreStartable
import com.android.systemui.screencapture.ScreenCaptureCoreStartable
import com.android.systemui.screencapture.common.ScreenCaptureReleasable
import com.android.systemui.screencapture.common.ScreenCaptureStartable
import com.android.systemui.screencapture.common.ui.viewmodel.DrawableLoaderViewModel
import com.android.systemui.screencapture.common.ui.viewmodel.DrawableLoaderViewModelImpl
import com.android.systemui.screencapture.data.repository.ScreenCaptureTracingRepository
import com.android.systemui.screencapture.data.repository.ScreenCaptureTracingRepositoryImpl
import com.android.systemui.screencapture.record.largescreen.ui.DirectoryPickerActivity
import com.android.systemui.screencapture.record.smallscreen.ui.SmallScreenPostRecordingActivity
import com.android.systemui.screencapture.ui.ShareScreenActivity
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import dagger.multibindings.Multibinds

/**
 * Copy of the AOSP ScreenCaptureModule without its ScreenCaptureComponent subcomponent.
 * [GoogleScreenCaptureModule] installs [GoogleScreenCaptureComponent] in its place, and stock
 * generates no AOSP ScreenCaptureComponent. The bindings are AOSP's; the name is ours.
 */
@Module
interface ScreenCaptureModuleGoogle {

    @Binds
    @IntoMap
    @ClassKey(ScreenCaptureCoreStartable::class)
    fun bindScreenCaptureUiStartable(impl: ScreenCaptureCoreStartable): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(ShareScreenActivity::class)
    fun bindsShareScreenActivity(impl: ShareScreenActivity): Activity

    @Binds
    @IntoMap
    @ClassKey(SmallScreenPostRecordingActivity::class)
    fun provideSmallScreenPostRecordingActivity(
        activity: SmallScreenPostRecordingActivity
    ): Activity

    @Binds
    @IntoMap
    @ClassKey(DirectoryPickerActivity::class)
    fun bindDirectoryPickerActivity(activity: DirectoryPickerActivity): Activity

    @Binds
    fun bindDrawableLoaderViewModel(impl: DrawableLoaderViewModelImpl): DrawableLoaderViewModel

    @Binds
    fun bindScreenCaptureTracingRepository(
        impl: ScreenCaptureTracingRepositoryImpl
    ): ScreenCaptureTracingRepository

    @Multibinds fun screenCaptureStartableSet(): Set<ScreenCaptureStartable>

    @Multibinds fun screenCaptureReleasableSet(): Set<ScreenCaptureReleasable>
}
