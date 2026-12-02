/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.launcher

import android.app.Service
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.people.PeopleSpaceUtils
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.external.CustomTile
import com.android.systemui.qs.panels.ui.viewmodel.toUiState
import com.android.systemui.qs.tileimpl.QSTileImpl
import java.util.concurrent.Executor
import javax.inject.Inject

/** Lets the launcher show and operate Quick Settings tiles. */
class LauncherTileService
@Inject
constructor(private val qsHost: QSHost, @Main private val executor: Executor) : Service() {
    private val callbacksMap = mutableMapOf<String, MutableList<QSTile.Callback>>()
    private val createdTilesMap = mutableMapOf<String, QSTile>()

    private val stub =
        object : ILauncherTileService.Stub() {
            override fun addTileListener(tileSpec: String, listener: ILauncherTileListener) {
                executor.execute { addTileListenerInternal(tileSpec, listener) }
            }

            override fun clearTileListeners(tileSpec: String) {
                executor.execute {
                    val tile = getTile(tileSpec, createIfNeeded = false) ?: return@execute
                    callbacksMap[tileSpec]?.forEach { tile.removeCallback(it) }
                    tile.setListening(this, false)
                    callbacksMap[tileSpec]?.clear()
                    if (createdTilesMap.remove(tileSpec, tile)) {
                        tile.destroy()
                    }
                }
            }

            override fun handleClick(tileSpec: String) {
                executor.execute { getTile(tileSpec, createIfNeeded = false)?.click(null) }
            }

            override fun handleLongClick(tileSpec: String) {
                executor.execute { getTile(tileSpec, createIfNeeded = false)?.longClick(null) }
            }

            override fun handleSecondaryClick(tileSpec: String) {
                executor.execute { getTile(tileSpec, createIfNeeded = false)?.secondaryClick(null) }
            }

            private fun addTileListenerInternal(tileSpec: String, listener: ILauncherTileListener) {
                val tile = getTile(tileSpec, createIfNeeded = true)
                if (tile == null) {
                    listener.onTileUpdated(
                        TileState().apply {
                            mUnSupported = true
                            mTileSpec = tileSpec
                        }
                    )
                    return
                }
                val callback = QSTile.Callback { state ->
                    onTileStateChanged(tileSpec, state, listener)
                }
                callbacksMap.getOrPut(tileSpec) { mutableListOf() }.add(callback)
                tile.addCallback(callback)
                tile.setListening(this, true)
            }

            private fun getTile(tileSpec: String, createIfNeeded: Boolean): QSTile? {
                qsHost.tiles
                    .firstOrNull { it.tileSpec == tileSpec }
                    ?.let {
                        return it
                    }
                if (tileSpec.startsWith(CustomTile.PREFIX)) {
                    Log.w(TAG, "Can't create a custom tile %s.".format(tileSpec))
                    return null
                }
                createdTilesMap[tileSpec]?.let {
                    return it
                }
                if (!createIfNeeded) {
                    Log.i(TAG, "Tile %s should be already created.".format(tileSpec))
                    return null
                }
                val tile = qsHost.createTile(tileSpec)
                if (tile == null) {
                    Log.e(TAG, "The created tile %s is null.".format(tileSpec))
                    return null
                }
                tile.tileSpec = tileSpec
                if (!tile.isAvailable) {
                    tile.destroy()
                    Log.e(TAG, "Tile %s is not available.".format(tileSpec))
                    return null
                }
                createdTilesMap[tileSpec] = tile
                return tile
            }
        }

    override fun onBind(intent: Intent?): IBinder = stub

    override fun onDestroy() {
        destroyTilesAndCallbacks()
        super.onDestroy()
    }

    private fun destroyTilesAndCallbacks() {
        executor.execute {
            HashSet(callbacksMap.keys).forEach { stub.clearTileListeners(it) }
            callbacksMap.clear()
            createdTilesMap.values.forEach { it.destroy() }
            createdTilesMap.clear()
        }
    }

    private fun onTileStateChanged(
        tileSpec: String,
        state: QSTile.State,
        listener: ILauncherTileListener,
    ) {
        val uiState = state.toUiState(applicationContext.resources)
        val accessibilityUiState = uiState.accessibilityUiState
        val tileState =
            TileState().apply {
                mTileSpec = tileSpec
                mState = uiState.visualState
                mLabel = uiState.label
                mSubtitle = uiState.secondaryLabel
                mIsTransient = state.isTransient
                val iconSupplier = state.iconSupplier
                mIcon = createIcon(if (iconSupplier != null) iconSupplier.get() else state.icon)
                mSupportClick = uiState.handlesMainClick
                mSupportLongClick = state.handlesLongClick
                mSupportSecondaryClick = state.handlesSecondaryClick
                mShowChevron = state !is QSTile.AdapterState || state.forceExpandIcon
                mContentDescription = accessibilityUiState.contentDescription
                mStateDescription = accessibilityUiState.stateDescription
                mIsBooleanState = state is QSTile.BooleanState
                mAccessibilityRole =
                    when (accessibilityUiState.accessibilityRole) {
                        Role.Switch -> TileState.ACCESSIBILITY_ROLE_SWITCH
                        Role.Button -> TileState.ACCESSIBILITY_ROLE_BUTTON
                        else -> TileState.ACCESSIBILITY_ROLE_NONE
                    }
                mToggleableState =
                    when (accessibilityUiState.toggleableState) {
                        ToggleableState.On -> TileState.TOGGLEABLE_STATE_ON
                        ToggleableState.Off -> TileState.TOGGLEABLE_STATE_OFF
                        else -> TileState.TOGGLEABLE_STATE_NONE
                    }
                mClickLabel = accessibilityUiState.clickLabel
            }
        try {
            listener.onTileUpdated(tileState)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to call onTileUpdated", e)
        }
    }

    private fun createIcon(icon: QSTile.Icon?): Icon? =
        when (icon) {
            is QSTileImpl.ResourceIcon -> Icon.createWithResource(applicationContext, icon.resId)
            is QSTileImpl.DrawableIconWithRes ->
                Icon.createWithResource(applicationContext, icon.resourceId)
            null -> {
                Log.d(TAG, "The icon is null from QS tile state")
                null
            }
            else -> {
                val bitmap =
                    PeopleSpaceUtils.convertDrawableToBitmap(icon.getDrawable(applicationContext))
                Icon.createWithBitmap(bitmap).also { bitmap?.recycle() }
            }
        }

    private companion object {
        const val TAG = "LauncherTileService"
    }
}
