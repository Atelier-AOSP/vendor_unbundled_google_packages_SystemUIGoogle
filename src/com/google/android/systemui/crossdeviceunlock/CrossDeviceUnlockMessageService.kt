/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.crossdeviceunlock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import android.view.View
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.shared.model.Text
import com.android.systemui.common.shared.model.TintedIcon
import com.android.systemui.dynamiccolors.R as DynamicColorsR
import com.android.systemui.res.R
import com.android.systemui.temporarydisplay.ViewPriority
import com.android.systemui.temporarydisplay.chipbar.ChipbarCoordinator
import com.android.systemui.temporarydisplay.chipbar.ChipbarEndItem
import com.android.systemui.temporarydisplay.chipbar.ChipbarInfo
import com.google.android.systemui.crossdeviceunlock.aidl.CrossDeviceUnlockMessage
import com.google.android.systemui.crossdeviceunlock.aidl.ICrossDeviceUnlockMessageService
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Shows the chipbar that the cross-device access service sends for a watch unlock. */
class CrossDeviceUnlockMessageService
@Inject
constructor(private val context: Context, private val chipbarCoordinator: ChipbarCoordinator) :
    LifecycleService() {

    // As in stock, onBind never hands out this binder.
    private val binder =
        object : ICrossDeviceUnlockMessageService.Stub() {
            override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
                val packages = context.packageManager.getPackagesForUid(Binder.getCallingUid())
                if (packages != null && packages.none { it in SUPPORTED_CALLERS }) {
                    throw SecurityException("Packages not supported: ${packages.contentToString()}")
                }
                return super.onTransact(code, data, reply, flags)
            }

            override fun updateCrossDeviceUnlockMessage(message: CrossDeviceUnlockMessage) {
                lifecycleScope.launch { updateCrossDeviceUnlockChipBar(message) }
            }
        }

    override fun onBind(intent: Intent): IBinder? {
        Log.w(TAG, "onBind: reject, service disabled!")
        return null
    }

    private fun updateCrossDeviceUnlockChipBar(message: CrossDeviceUnlockMessage) {
        val startIcon =
            message.icon?.let { BitmapDrawable(context.resources, it) }
                ?: context.getDrawable(R.drawable.ic_watch)
        if (startIcon == null) {
            Log.w(TAG, "updateCrossDeviceUnlockChipBar: start icon is necessary")
            return
        }
        val title = message.title
        if (title == null) {
            Log.w(TAG, "updateCrossDeviceUnlockChipBar: title is necessary")
            return
        }
        val timeout = if (message.timeout == -1) DEFAULT_TIMEOUT_MS else message.timeout
        chipbarCoordinator.displayView(
            ChipbarInfo(
                startIcon =
                    TintedIcon(
                        Icon.Loaded(startIcon, contentDescription = null),
                        DynamicColorsR.color.materialColorOnSecondaryFixed,
                    ),
                text = Text.Loaded(title.toString()),
                endItem = getEndButton(message.action, message.actionIntent),
                windowTitle = WINDOW_TITLE,
                wakeReason = WAKE_REASON,
                timeoutMs = timeout,
                id = CHIPBAR_ID,
                priority = ViewPriority.NORMAL,
                instanceId = null,
            )
        )
    }

    private fun getEndButton(action: String?, pendingIntent: PendingIntent?): ChipbarEndItem? {
        if (action == null || pendingIntent == null) {
            return null
        }
        val listener = View.OnClickListener {
            pendingIntent.send(0, null, null)
            chipbarCoordinator.removeView(CHIPBAR_ID, "End button clicked")
        }
        return ChipbarEndItem.Button(Text.Loaded(action), listener)
    }

    private companion object {
        const val TAG = "CDUMsgService"
        const val WINDOW_TITLE = "CrossDeviceUnlock"
        const val WAKE_REASON = "CrossDeviceUnlock triggered"
        const val CHIPBAR_ID = "CrossDeviceUnlock ChipBar"
        const val DEFAULT_TIMEOUT_MS = 2500
        val SUPPORTED_CALLERS = setOf("com.google.android.crossdeviceaccessservice")
    }
}
