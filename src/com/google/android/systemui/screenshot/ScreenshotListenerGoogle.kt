/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot

import android.accounts.AccountManager
import android.content.ClipData
import android.content.ContentProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemProperties
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import com.android.systemui.broadcast.BroadcastSender
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.screenshot.ScreenshotListener
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * On internal devices (dev keys, pre-MP hardware or a Googler account), sends every saved
 * screenshot to the Pixel watermark app.
 */
class ScreenshotListenerGoogle
@Inject
constructor(
    // ??? Stock injects the application context but never reads it.
    @Application context: Context,
    private val accountManager: AccountManager,
    private val userManager: UserManager,
    private val broadcastSender: BroadcastSender,
    @Background private val bgDispatcher: CoroutineDispatcher,
) : ScreenshotListener {

    override fun onScreenshotSaved(uri: Uri, user: UserHandle, packageName: String) {
        CoroutineScope(bgDispatcher).launch {
            if (!isInternalDevice()) {
                return@launch
            }
            try {
                val uriWithUser = ContentProvider.maybeAddUserId(uri, user.identifier)
                val intent =
                    Intent(ACTION_SCREENSHOT_GENERATION).apply {
                        setPackage(WATERMARK_PACKAGE)
                        clipData = ClipData.newRawUri("screenshot", uriWithUser)
                        putExtra(Intent.EXTRA_STREAM, uriWithUser)
                        putExtra(EXTRA_SOURCE_PACKAGE, packageName)
                        addFlags(
                            Intent.FLAG_RECEIVER_FOREGROUND or
                                Intent.FLAG_RECEIVER_INCLUDE_BACKGROUND
                        )
                    }
                val targetUser =
                    userManager.userProfiles?.firstOrNull {
                        userManager.isManagedProfile(it.identifier)
                    } ?: user
                broadcastSender.sendBroadcastAsUser(intent, targetUser)
                Log.i(TAG, "Successfully sent watermark broadcast to user profile: $targetUser")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send watermark broadcast", e)
            }
        }
    }

    private fun isInternalDevice(): Boolean {
        val devkeyAllow = SystemProperties.get("ro.boot.devkey-allow", "")
        if (devkeyAllow == "yes") {
            return true
        }
        if (devkeyAllow.isEmpty()) {
            val revision =
                SystemProperties.get("ro.revision", "").ifEmpty {
                    SystemProperties.get("ro.boot.revision", "").ifEmpty {
                        SystemProperties.get("ro.boot.hardware.revision", "")
                    }
                }
            if (!revision.startsWith("MP")) {
                return true
            }
        }
        return hasGooglerAccount()
    }

    private fun hasGooglerAccount(): Boolean =
        try {
            userManager.userProfiles?.any { profile ->
                accountManager.getAccountsByTypeAsUser(GOOGLE_ACCOUNT_TYPE, profile).any {
                    it.name.endsWith(GOOGLER_DOMAIN, ignoreCase = true)
                }
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "Error checking for Googler accounts across profiles", e)
            false
        }

    private companion object {
        const val TAG = "ScreenshotListenerGoogle"
        const val WATERMARK_PACKAGE = "com.google.android.apps.pixel.sphyrnidae"
        const val ACTION_SCREENSHOT_GENERATION =
            "com.google.android.apps.pixel.sphyrnidae.ACTION_SCREENSHOT_GENERATION"
        const val EXTRA_SOURCE_PACKAGE = "extra_source_package"
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        const val GOOGLER_DOMAIN = "@google.com"
    }
}
