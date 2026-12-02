/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.app.tracing.coroutines.runBlockingTraced as runBlocking
import com.android.internal.logging.MetricsLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.asQSTileIcon
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfigProvider
import com.android.systemui.qs.tiles.base.shared.model.QSTileState
import com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor.DesktopEffectsTileDataInteractor
import com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor.DesktopEffectsTileUserActionInteractor
import com.google.android.systemui.qs.tiles.impl.desktopeffects.ui.mapper.DesktopEffectsTileMapper
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Quick Settings tile that opens the desktop camera and microphone effects dialog. */
class DesktopEffectsTile
@Inject
constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
    qsTileConfigProvider: QSTileConfigProvider,
    private val dataInteractor: DesktopEffectsTileDataInteractor,
    private val userActionInteractor: DesktopEffectsTileUserActionInteractor,
    private val tileMapper: DesktopEffectsTileMapper,
) :
    QSTileImpl<QSTile.State>(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
    ) {

    private lateinit var tileState: QSTileState
    private val config = qsTileConfigProvider.getConfig(TILE_SPEC)

    init {
        lifecycle.coroutineScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                dataInteractor.tileData(host.userId).collect { refreshState(it) }
            }
        }
    }

    // Stock compiles availability to false, so the tile is never shown.
    override fun isAvailable(): Boolean = false

    override fun getTileLabel(): CharSequence =
        mContext.getString(R.string.qs_desktop_effects_label)

    override fun newTileState(): QSTile.State = QSTile.State().apply { state = Tile.STATE_INACTIVE }

    override fun handleClick(expandable: Expandable?) {
        runBlocking { userActionInteractor.handleClick(host.userId, expandable) }
    }

    override fun getLongClickIntent(): Intent? = null

    override fun handleUpdateState(state: QSTile.State?, arg: Any?) {
        val model = runBlocking { dataInteractor.getCurrentTileModel(host.userId) }
        tileState = tileMapper.map(config, model)
        state?.apply {
            this.state = tileState.activationState.legacyState
            icon = tileState.icon?.asQSTileIcon()
            label = tileState.label
            secondaryLabel = tileState.secondaryLabel
            contentDescription = tileState.contentDescription
            expandedAccessibilityClassName = tileState.expandedAccessibilityClassName
            handlesLongClick = false
        }
    }

    companion object {
        const val TILE_SPEC = "desktopeffects"
    }
}
