/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus.education

import android.content.Intent
import android.widget.Toast
import com.android.internal.logging.UiEventLogger
import com.android.systemui.log.DebugLogger.debugLog
import com.android.systemui.settings.UserTracker
import com.google.android.systemui.res.R
import com.google.android.systemui.stylus.StylusUiEvent
import javax.inject.Inject

/** Launches the pairing education of the Pixel accessory companion app. */
class MaestroCompanionStarter
@Inject
constructor(private val userTracker: UserTracker, private val uiEventLogger: UiEventLogger) {

    enum class Address(val value: String) {
        PAIR_EDUCATION_STYLUS("PAIR_EDUCATION"),
        PAIR_EDUCATION_KEYBOARD("PAIR_EDUCATION_2"),
    }

    fun startMaestroCompanion(address: Address) {
        when (address) {
            Address.PAIR_EDUCATION_STYLUS ->
                if (tryLaunchIntent(address)) {
                    uiEventLogger.log(
                        StylusUiEvent.STYLUS_OOBE_STARTED_BLUETOOTH_DISABLED,
                        userTracker.userId,
                        userTracker.userContext.packageName,
                    )
                } else {
                    showPressButtonToPairToast()
                }
            Address.PAIR_EDUCATION_KEYBOARD ->
                tryLaunchIntent(address) { putExtra(EXTRA_FROM_SETUP_WIZARD, false) }
        }
    }

    private fun tryLaunchIntent(address: Address, configure: Intent.() -> Unit = {}): Boolean {
        val intent =
            userTracker.userContext.packageManager.getLaunchIntentForPackage(PACKAGE_NAME)
                ?: run {
                    // ??? The release DebugLogger drops the messages.
                    debugLog { "Companion app not installed" }
                    return false
                }
        intent.putExtra(EXTRA_ADDRESS, address.value)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.configure()
        return try {
            userTracker.userContext.startActivityAsUser(intent, userTracker.userHandle)
            true
        } catch (e: Throwable) {
            debugLog { "Failed to launch the companion app" }
            false
        }
    }

    private fun showPressButtonToPairToast() {
        Toast.makeText(
                userTracker.userContext,
                R.string.set_pairing_prompt_toast_content,
                Toast.LENGTH_LONG,
            )
            .show()
    }

    private companion object {
        const val PACKAGE_NAME = "com.google.android.apps.pixel.ensemble"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_FROM_SETUP_WIZARD = "FROM_SETUP_WIZARD"
    }
}
