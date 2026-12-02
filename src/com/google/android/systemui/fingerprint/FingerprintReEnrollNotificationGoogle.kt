/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.fingerprint

import android.hardware.biometrics.BiometricFingerprintConstants.FINGERPRINT_ACQUIRED_VENDOR_BASE
import com.android.systemui.biometrics.FingerprintReEnrollNotification
import javax.inject.Inject

class FingerprintReEnrollNotificationGoogle @Inject constructor() :
    FingerprintReEnrollNotification {

    override fun isFingerprintReEnrollRequested(msgId: Int): Boolean =
        msgId == RE_ENROLL_OPTIONAL || msgId == RE_ENROLL_FORCED

    override fun isFingerprintReEnrollForced(msgId: Int): Boolean = msgId == RE_ENROLL_FORCED

    private companion object {
        // Vendor acquired codes of the Pixel fingerprint HAL.
        const val RE_ENROLL_OPTIONAL = FINGERPRINT_ACQUIRED_VENDOR_BASE + 40
        const val RE_ENROLL_FORCED = FINGERPRINT_ACQUIRED_VENDOR_BASE + 50
    }
}
