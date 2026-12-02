/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.crossdeviceunlock

import android.app.Service
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

@Module
interface CrossDeviceUnlockModule {
    @Binds
    @IntoMap
    @ClassKey(CrossDeviceUnlockMessageService::class)
    fun bindCrossDeviceUnlockMessageService(service: CrossDeviceUnlockMessageService): Service
}
