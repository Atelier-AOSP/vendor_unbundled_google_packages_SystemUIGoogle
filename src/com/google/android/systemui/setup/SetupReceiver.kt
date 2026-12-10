/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.setup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.internal.logging.UiEventLogger
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.data.quickaffordance.BuiltInKeyguardQuickAffordanceKeys
import com.android.systemui.keyguard.domain.interactor.KeyguardQuickAffordanceInteractor
import com.android.systemui.keyguard.shared.quickaffordance.KeyguardQuickAffordancePosition
import com.android.systemui.wallet.controller.QuickAccessWalletController
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Applies iOS-like defaults (lockscreen shortcuts, double tap power for Wallet) when Pixel Setup
 * Wizard reports a switch from an iOS device.
 */
@SysUISingleton
class SetupReceiver
@Inject
constructor(
    @Background private val backgroundScope: CoroutineScope,
    private val keyguardQuickAffordanceInteractor: KeyguardQuickAffordanceInteractor,
    private val quickAccessWalletController: QuickAccessWalletController,
    private val uiEventLogger: UiEventLogger,
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PLATFORM_SWITCH) {
            Log.w(TAG, "Not the expected action: ${intent.action}, skipping.")
            return
        }
        val sourceDeviceType = intent.getStringExtra(EXTRA_SOURCE_DEVICE_TYPE)
        val updateLockscreenShortcut =
            intent.getBooleanExtra(EXTRA_UPDATE_LOCKSCREEN_SHORTCUT, false)
        val updateDoubleTapToOpenWallet =
            intent.getBooleanExtra(EXTRA_UPDATE_DOUBLE_TAP_TO_OPEN_WALLET, false)
        Log.i(
            TAG,
            "sourceDeviceType=$sourceDeviceType, " +
                "updateLockscreenShortcut=$updateLockscreenShortcut, " +
                "updateDoubleTapToOpenWallet=$updateDoubleTapToOpenWallet",
        )
        if (sourceDeviceType != SOURCE_DEVICE_TYPE_IOS) return

        backgroundScope.launch {
            val walletAvailable = quickAccessWalletController.walletClient.isWalletServiceAvailable
            Log.i(TAG, "isWalletServiceAvailable=$walletAvailable")
            var doubleTapUpdated = false
            if (updateDoubleTapToOpenWallet && walletAvailable) {
                Log.i(TAG, "Updating double tap to open wallet")
                doubleTapUpdated =
                    quickAccessWalletController.setupDoubleTapPowerButtonToOpenWallet()
                Log.i(TAG, "Double tap to open wallet updated: $doubleTapUpdated")
            }
            val lockscreenUpdated = updateLockscreenShortcut && updateLockscreenSettings()

            var result = if (walletAvailable) RESULT_WALLET_AVAILABLE else 0
            if (doubleTapUpdated) result = result or RESULT_DOUBLE_TAP_UPDATED
            if (lockscreenUpdated) result = result or RESULT_LOCKSCREEN_SHORTCUTS_UPDATED
            uiEventLogger.logWithPosition(
                SetupUiEvent.SETUP_APPLY_SETTINGS_RESULT,
                /* uid= */ 0,
                /* packageName= */ null,
                result,
            )
        }
    }

    private suspend fun updateLockscreenSettings(): Boolean {
        Log.i(TAG, "Updating lockscreen shortcuts")
        val startUpdated =
            keyguardQuickAffordanceInteractor.select(
                KeyguardQuickAffordancePosition.BOTTOM_START.toSlotId(),
                BuiltInKeyguardQuickAffordanceKeys.FLASHLIGHT,
            )
        val endUpdated =
            keyguardQuickAffordanceInteractor.select(
                KeyguardQuickAffordancePosition.BOTTOM_END.toSlotId(),
                BuiltInKeyguardQuickAffordanceKeys.CAMERA,
            )
        return startUpdated && endUpdated
    }

    private companion object {
        const val TAG = "SetupReceiver"
        const val EXTRA_SOURCE_DEVICE_TYPE = "source_device_type"
        const val EXTRA_UPDATE_LOCKSCREEN_SHORTCUT = "update_lockscreen_shortcut"
        const val EXTRA_UPDATE_DOUBLE_TAP_TO_OPEN_WALLET = "update_double_tap_to_open_wallet"
        const val SOURCE_DEVICE_TYPE_IOS = "ios"

        // Bits of the SETUP_APPLY_SETTINGS_RESULT position.
        const val RESULT_WALLET_AVAILABLE = 1
        const val RESULT_DOUBLE_TAP_UPDATED = 2
        const val RESULT_LOCKSCREEN_SHORTCUTS_UPDATED = 4
    }
}

internal const val ACTION_PLATFORM_SWITCH = "com.google.android.pixel.setupwizard.PLATFORM_SWITCH"
