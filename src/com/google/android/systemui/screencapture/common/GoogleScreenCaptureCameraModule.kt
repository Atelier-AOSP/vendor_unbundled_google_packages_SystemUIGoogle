/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screencapture.common

import android.content.Context
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.screencapture.common.ReferenceScreenCaptureCameraModule
import com.android.systemui.screencapture.common.ScreenCaptureReleasable
import com.android.systemui.screencapture.common.ScreenCaptureScope
import com.android.systemui.screencapture.common.ScreenCaptureStartable
import com.android.systemui.screencapture.record.camera.data.repository.ScreenRecordCameraRepository
import com.android.systemui.screencapture.record.camera.data.repository.ScreenRecordCameraRepositoryImpl
import com.android.systemui.screencapture.record.camera.domain.interactor.ScreenCaptureCameraHintInteractor
import com.android.systemui.screencapture.record.camera.domain.interactor.ScreenRecordCameraInteractor
import com.android.systemui.screencapture.record.camera.domain.interactor.ScreenRecordCameraSurfaceInteractor
import com.android.systemui.user.data.repository.UserRepository
import com.google.android.systemui.screencapture.record.camera.data.repository.GoogleScreenRecordCameraRepositoryImpl
import com.google.android.systemui.screenrecord.service.camera.ScreenRecordCameraManager
import com.google.android.systemui.screenrecord.service.camera.ScreenRecordCameraManagerImpl
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope

/**
 * Replaces [ReferenceScreenCaptureCameraModule] in [GoogleScreenCaptureComponent]: the same
 * startables, with the Pixel camera stream provider behind [ScreenRecordCameraRepository]. The
 * module name is reconstructed.
 */
@Module
interface GoogleScreenCaptureCameraModule {
    @Binds
    @IntoSet
    fun bindScreenRecordCameraSurfaceInteractorReleasable(
        interactor: ScreenRecordCameraSurfaceInteractor
    ): ScreenCaptureReleasable

    @Binds
    @IntoSet
    fun bindScreenRecordCameraInteractorStartable(
        interactor: ScreenRecordCameraInteractor
    ): ScreenCaptureStartable

    @Binds
    @IntoSet
    fun bindScreenCaptureCameraHintInteractor(
        interactor: ScreenCaptureCameraHintInteractor
    ): ScreenCaptureStartable

    companion object {
        // ??? Names: R8 inlined this provider. The AOSP repository is injected but never read;
        // whatever chose between the two was removed.
        @Provides
        fun provideScreenRecordCameraRepository(
            aospRepository: Lazy<ScreenRecordCameraRepositoryImpl>,
            googleRepository: Lazy<GoogleScreenRecordCameraRepositoryImpl>,
        ): ScreenRecordCameraRepository = googleRepository.get()

        /** Bound to the user selected when the screen capture session starts, as in stock. */
        @Provides
        @ScreenCaptureScope
        fun provideScreenRecordCameraManager(
            @Application context: Context,
            userRepository: UserRepository,
            @Application scope: CoroutineScope,
            @Background backgroundContext: CoroutineContext,
        ): ScreenRecordCameraManager =
            ScreenRecordCameraManagerImpl(
                context,
                userRepository.selectedUser.value.userInfo.userHandle,
                scope,
                backgroundContext,
            )
    }
}
