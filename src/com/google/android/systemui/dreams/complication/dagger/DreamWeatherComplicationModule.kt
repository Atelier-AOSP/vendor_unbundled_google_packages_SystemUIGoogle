/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.complication.dagger

import com.android.systemui.CoreStartable
import com.google.android.systemui.dreams.complication.DreamWeatherComplication
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

@Module(subcomponents = [DreamWeatherComplicationComponent::class])
interface DreamWeatherComplicationModule {
    @Binds
    @IntoMap
    @ClassKey(DreamWeatherComplication.Registrant::class)
    fun bindDreamWeatherComplicationRegistrant(
        registrant: DreamWeatherComplication.Registrant
    ): CoreStartable
}
