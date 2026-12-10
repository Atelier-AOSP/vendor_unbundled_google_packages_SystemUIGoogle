/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.notification.row.NotificationUiEligibilityChecker
import com.google.android.systemui.dagger.GeminiIntelligenceModule.SUPPORTS_GEMINI_INTELLIGENCE
import javax.inject.Inject
import javax.inject.Named

/**
 * Gives the animated background to notifications from Gemini that ask for computer control, and to
 * animated notifications from trusted Google apps, when Gemini Intelligence is supported.
 */
@SysUISingleton
class NotificationUiEligibilityCheckerGoogleImpl
@Inject
constructor(
    @Named(SUPPORTS_GEMINI_INTELLIGENCE) private val isGeminiIntelligenceSupported: Boolean
) : NotificationUiEligibilityChecker {

    private val geminiPackageNames = setOf(PACKAGE_GEMINI, PACKAGE_GOOGLE_SEARCH)
    private val trustedPackageNames = buildSet {
        addAll(geminiPackageNames)
        add(PACKAGE_DIGITAL_WELLBEING)
        add(PACKAGE_GOOGLE_DIALER)
    }

    override fun eligibleForAnimatedBackgroundUi(sbn: StatusBarNotification): Boolean {
        if (!isGeminiIntelligenceSupported) return false
        return isComputerControlFromGemini(sbn) || isAnimatedFromTrustedPackage(sbn)
    }

    private fun isComputerControlFromGemini(sbn: StatusBarNotification): Boolean =
        isEligibleForAnimation(sbn) &&
            sbn.notification?.hasFlag(Notification.FLAG_COMPUTER_CONTROL) == true &&
            sbn.packageName in geminiPackageNames

    private fun isAnimatedFromTrustedPackage(sbn: StatusBarNotification): Boolean =
        isEligibleForAnimation(sbn) &&
            sbn.notification?.extras?.getBoolean(EXTRA_IS_ANIMATED) == true &&
            sbn.packageName in trustedPackageNames

    companion object {
        private const val PACKAGE_GEMINI = "com.google.android.apps.bard"
        private const val PACKAGE_GOOGLE_SEARCH = "com.google.android.googlequicksearchbox"
        private const val PACKAGE_DIGITAL_WELLBEING = "com.google.android.apps.wellbeing"
        private const val PACKAGE_GOOGLE_DIALER = "com.google.android.dialer"

        private const val EXTRA_IS_ANIMATED = "android.extra.IS_ANIMATED"

        /** Group summaries and colorized notifications never get the animated background. */
        private fun isEligibleForAnimation(sbn: StatusBarNotification): Boolean =
            sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 &&
                sbn.notification.flags and Notification.FLAG_AUTOGROUP_SUMMARY == 0 &&
                sbn.notification?.extras?.getBoolean(Notification.EXTRA_COLORIZED) != true
    }
}
