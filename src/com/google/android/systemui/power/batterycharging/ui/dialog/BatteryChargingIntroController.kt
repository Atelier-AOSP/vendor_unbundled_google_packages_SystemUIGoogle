/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.ui.dialog

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.res.R as AR
import com.android.systemui.statusbar.phone.SystemUIBottomSheetDialog
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Shows the first-use introduction for Extreme Charging Mode. */
@SysUISingleton
class BatteryChargingIntroController
@Inject
constructor(
    private val context: Context,
    private val introDelegateFactory: BatteryChargingIntroDelegate.Factory,
    private val bottomSheetFactory: SystemUIBottomSheetDialog.Factory,
    private val windowLayout: BatteryChargingIntroDelegate.BatteryChargingWindowLayout,
    private val activityStarter: ActivityStarter,
    @Main private val mainDispatcher: CoroutineDispatcher,
) {
    /** Returns whether the user confirmed turning the mode on. */
    suspend fun showIntroScreen(): Boolean =
        withContext(mainDispatcher) {
            suspendCancellableCoroutine { continuation ->
                val delegate =
                    introDelegateFactory.create(
                        onConfirm = {
                            Log.d(TAG, "User confirm to enable battery charging.")
                            if (continuation.isActive) continuation.resume(true)
                        },
                        onCancel = {
                            Log.d(TAG, "User dismissed intro without enabling.")
                            if (continuation.isActive) continuation.resume(false)
                        },
                        onLearnMore = {
                            Log.d(TAG, "User clicked Learn More.")
                            try {
                                activityStarter.postStartActivityDismissingKeyguard(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(
                                            context.getString(
                                                R.string.battery_charging_intro_dialog_help_url
                                            )
                                        ),
                                    ),
                                    0,
                                )
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to open the help article.", e)
                            }
                            if (continuation.isActive) continuation.resume(false)
                        },
                    )
                val dialog =
                    bottomSheetFactory.create(
                        delegate,
                        windowLayout,
                        AR.style.Theme_SystemUI_Dialog,
                    )
                dialog.setOnDismissListener {
                    if (continuation.isActive) continuation.resume(false)
                }
                dialog.show()
                Log.d(TAG, "Show first time intro screen.")
                continuation.invokeOnCancellation { dialog.dismiss() }
            }
        }

    private companion object {
        const val TAG = "BatteryChargingIntroController"
    }
}
