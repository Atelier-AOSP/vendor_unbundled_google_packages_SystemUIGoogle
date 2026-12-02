/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.vpn

import com.android.systemui.CoreStartable
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

@Module
interface VpnModule {
    @Binds
    @IntoMap
    @ClassKey(AdaptivePPNService::class)
    fun bindAdaptivePPNService(service: AdaptivePPNService): CoreStartable
}
