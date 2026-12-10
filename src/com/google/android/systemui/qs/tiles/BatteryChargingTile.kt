/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.service.quicksettings.Tile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.repeatOnLifecycle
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
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor.BatteryChargingTileDataInteractor
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.interactor.BatteryChargingTileUserActionInteractor
import com.google.android.systemui.qs.tiles.impl.batterycharging.domain.model.BatteryChargingTileModel
import com.google.android.systemui.qs.tiles.impl.batterycharging.ui.mapper.BatteryChargingTileMapper
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** Quick Settings tile that toggles Extreme Charging Mode. */
class BatteryChargingTile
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
    private val dataInteractor: BatteryChargingTileDataInteractor,
    private val userActionInteractor: BatteryChargingTileUserActionInteractor,
    private val tileMapper: BatteryChargingTileMapper,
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

    private var tileState: QSTileState? = null
    private val config = qsTileConfigProvider.getConfig(TILE_SPEC)

    init {
        lifecycle.coroutineScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // ??? The tile data does not depend on its arguments; stock dropped them.
                dataInteractor.tileData(UserHandle.of(host.userId), emptyFlow()).collect {
                    refreshState(it)
                }
            }
        }
    }

    override fun isAvailable(): Boolean = dataInteractor.interactor.isActivityAvailable.value

    override fun getTileLabel(): CharSequence =
        mContext.getString(R.string.qs_battery_charging_tile_label)

    override fun newTileState(): QSTile.State = QSTile.State().apply { state = Tile.STATE_INACTIVE }

    override fun handleClick(expandable: Expandable?) {
        lifecycle.coroutineScope.launch { userActionInteractor.handleClick(null) }
    }

    override fun getLongClickIntent(): Intent =
        BatteryChargingTileUserActionInteractor.BATTERY_CHARGING_INTENT

    override fun handleUpdateState(state: QSTile.State?, arg: Any?) {
        if (state == null) return
        val model = arg as? BatteryChargingTileModel ?: return
        val newTileState = tileMapper.map(config, model)
        tileState = newTileState
        state.state = newTileState.activationState.legacyState
        state.icon = newTileState.icon?.asQSTileIcon()
        state.label = newTileState.label
        state.secondaryLabel = newTileState.secondaryLabel
        state.contentDescription = newTileState.contentDescription
        state.expandedAccessibilityClassName = newTileState.expandedAccessibilityClassName
        state.handlesLongClick =
            newTileState.supportedActions.contains(QSTileState.UserAction.LONG_CLICK)
    }

    companion object {
        const val TILE_SPEC = "battery_charging"
    }
}
