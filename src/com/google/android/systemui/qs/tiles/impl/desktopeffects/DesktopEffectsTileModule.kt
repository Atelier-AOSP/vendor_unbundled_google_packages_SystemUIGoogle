/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.desktopeffects

import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.shared.model.TileCategory
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileAvailabilityInteractor
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileUIConfig
import com.android.systemui.qs.tiles.base.ui.viewmodel.QSTileViewModel
import com.android.systemui.qs.tiles.base.ui.viewmodel.QSTileViewModelFactory
import com.android.systemui.statusbar.quickactions.av.shared.model.DesktopEffectModel
import com.google.android.systemui.qs.tiles.DesktopEffectsTile
import com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor.DesktopEffectsTileDataInteractor
import com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor.DesktopEffectsTileUserActionInteractor
import com.google.android.systemui.qs.tiles.impl.desktopeffects.ui.mapper.DesktopEffectsTileMapper
import com.google.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
interface DesktopEffectsTileModule {

    @Binds
    @IntoMap
    @StringKey(DesktopEffectsTile.TILE_SPEC)
    fun bindDesktopEffectsTile(tile: DesktopEffectsTile): QSTileImpl<*>

    @Binds
    @IntoMap
    @StringKey(DesktopEffectsTile.TILE_SPEC)
    fun bindDesktopEffectsTileAvailabilityInteractor(
        impl: DesktopEffectsTileDataInteractor
    ): QSTileAvailabilityInteractor

    companion object {
        @Provides
        @IntoMap
        @StringKey(DesktopEffectsTile.TILE_SPEC)
        fun provideDesktopEffectsTileConfig(uiEventLogger: QsEventLogger): QSTileConfig =
            QSTileConfig(
                tileSpec = TileSpec.create(DesktopEffectsTile.TILE_SPEC),
                uiConfig =
                    QSTileUIConfig.Resource(
                        iconRes = R.drawable.qs_desktop_effects_icon,
                        labelRes = R.string.qs_desktop_effects_label,
                    ),
                instanceId = uiEventLogger.getNewInstanceId(),
                category = TileCategory.UTILITIES,
            )

        @Provides
        @IntoMap
        @StringKey(DesktopEffectsTile.TILE_SPEC)
        fun provideDesktopEffectsTileViewModel(
            factory: QSTileViewModelFactory.Static<DesktopEffectModel>,
            mapper: DesktopEffectsTileMapper,
            stateInteractor: DesktopEffectsTileDataInteractor,
            userActionInteractor: DesktopEffectsTileUserActionInteractor,
        ): QSTileViewModel =
            factory.create(
                TileSpec.create(DesktopEffectsTile.TILE_SPEC),
                userActionInteractor,
                stateInteractor,
                mapper,
            )
    }
}
