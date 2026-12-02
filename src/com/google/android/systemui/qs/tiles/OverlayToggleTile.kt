/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles

import android.content.Intent
import android.content.om.OverlayManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.service.quicksettings.Tile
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
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import javax.inject.Inject

/**
 * Debug tile that toggles the first Google overlay targeting SystemUI and restarts SystemUI. As in
 * stock it is never available, so the QS pipeline never shows it.
 */
class OverlayToggleTile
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
    private val om: OverlayManager,
) :
    QSTileImpl<QSTile.BooleanState>(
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
    private var overlayLabel: CharSequence? = null
    private var overlayPackage: String? = null

    override fun isAvailable() = false

    override fun newTileState() = QSTile.BooleanState()

    override fun handleClick(expandable: Expandable?) {
        val overlayPackage = overlayPackage ?: return
        val state = state ?: return
        om.setEnabled(overlayPackage, state.state != Tile.STATE_ACTIVE, UserHandle.CURRENT)
        refreshState("Restarting...")
        Thread.sleep(RESTART_DELAY_MS)
        Process.killProcess(Process.myPid())
    }

    override fun handleLongClick(expandable: Expandable?) {}

    override fun getLongClickIntent(): Intent? = null

    override fun handleUpdateState(state: QSTile.BooleanState, arg: Any?) {
        val pm = mContext.packageManager
        state.state = Tile.STATE_UNAVAILABLE
        state.label = "No overlay"
        val info =
            om.getOverlayInfosForTarget(SYSTEMUI_PACKAGE, UserHandle.CURRENT)?.firstOrNull {
                it.packageName.startsWith(GOOGLE_PACKAGE_PREFIX)
            } ?: return
        if (overlayPackage != info.packageName) {
            overlayPackage = info.packageName
            overlayLabel = pm.getPackageInfo(info.packageName, 0).applicationInfo?.loadLabel(pm)
        }
        state.value = info.isEnabled
        state.state = if (info.isEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        state.icon = maybeLoadResourceIcon(com.android.internal.R.drawable.stat_sys_adb)
        state.label = overlayLabel
        state.secondaryLabel = arg?.toString() ?: if (info.isEnabled) "Enabled" else "Disabled"
    }

    override fun getMetricsCategory() = -1

    override fun getTileLabel(): CharSequence = "Overlay"

    companion object {
        const val TILE_SPEC = "ott"
        private const val SYSTEMUI_PACKAGE = "com.android.systemui"
        private const val GOOGLE_PACKAGE_PREFIX = "com.google."
        private const val RESTART_DELAY_MS = 250L
    }
}
