/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.dagger

import android.content.Context
import android.media.AudioManager
import android.media.Spatializer
import com.android.settingslib.bluetooth.LocalBluetoothManager
import com.android.settingslib.media.data.repository.SpatializerRepository
import com.android.settingslib.media.data.repository.SpatializerRepositoryImpl
import com.android.settingslib.media.domain.interactor.SpatializerInteractor
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.google.android.settingslib.dcservice.DcServiceClient
import com.google.android.settingslib.dcservice.DcServiceClientImpl
import com.google.android.systemui.volume.panel.SpatializerWrapper
import dagger.Module
import dagger.Provides
import kotlin.coroutines.CoroutineContext

/**
 * [com.android.systemui.volume.dagger.SpatializerModule] that asks DC-Service about head tracking.
 * Unscoped as on stock.
 */
@Module
interface SpatializerGoogleModule {

    companion object {

        @Provides
        fun provideDcServiceClient(
            @Application context: Context,
            localBluetoothManager: LocalBluetoothManager?,
        ): DcServiceClient = DcServiceClientImpl(context, localBluetoothManager!!)

        @Provides
        fun provideSpatializer(
            audioManager: AudioManager,
            dcServiceClient: DcServiceClient,
            localBluetoothManager: LocalBluetoothManager?,
        ): Spatializer = SpatializerWrapper(audioManager, dcServiceClient, localBluetoothManager)

        @Provides
        fun provideSpatializerRepository(
            spatializer: Spatializer,
            @Background backgroundContext: CoroutineContext,
        ): SpatializerRepository = SpatializerRepositoryImpl(spatializer, backgroundContext)

        @Provides
        fun provideSpatializerInteractor(repository: SpatializerRepository): SpatializerInteractor =
            SpatializerInteractor(repository)
    }
}
