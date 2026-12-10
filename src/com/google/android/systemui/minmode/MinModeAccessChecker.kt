/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Build
import android.os.Process
import android.util.Log
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import javax.inject.Inject

/** Allows only allowlisted callers signed with a minmode client certificate. */
class MinModeAccessChecker @Inject constructor(private val context: Context) {
    private val allowedSignaturesProd =
        setOf(
            "f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
            "3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a",
        )
    private val allowedSignaturesDev =
        setOf(
            "1975b2f17177bc89a5dff31f9e64a6cae281a53dc1d1d59b1d147fe1c82afa00",
            "301aa3cb081134501c45f1422abc66c24224fd5ded5fdc8f17e697176fd866aa",
        )
    private val allowedPackages = setOf("com.google.android.apps.maps")

    /**
     * Throws [SecurityException] unless an allowed package of [callingUid] has an allowed
     * signature. Dev builds also let root read.
     */
    fun checkAccess(callingUid: Int, isWrite: Boolean) {
        if (!isWrite && allowDevSigned() && callingUid == Process.ROOT_UID) {
            Log.w(TAG, "Allowing read access to root caller on dev build")
            return
        }
        val packageManager = context.packageManager
        val packages = packageManager.getPackagesForUid(callingUid)
        if (packages == null || packages.isEmpty()) {
            Log.w(TAG, "No packages found for caller UID: $callingUid; denying access")
            throw SecurityException("Access denied. No packages found for caller")
        }
        for (packageName in packages) {
            if (packageName == null) {
                Log.d(TAG, "Found null package name for UID $callingUid, skipping.")
                continue
            }
            if (packageName !in allowedPackages) {
                Log.d(TAG, "Package $packageName is not allowed.")
                continue
            }
            try {
                val signingInfo =
                    getSigningInfo(
                        packageManager.getPackageInfo(
                            packageName,
                            PackageManager.GET_SIGNING_CERTIFICATES,
                        )
                    )
                if (signingInfo == null) {
                    Log.w(TAG, "SigningInfo is null for '$packageName'. Cannot verify signature.")
                    continue
                }
                val history = signingInfo.signingCertificateHistory
                if (history == null || history.isEmpty()) {
                    Log.w(TAG, "Unable to get signing certificate history for '$packageName'.")
                    continue
                }
                for (signature in history) {
                    val sha256 = signatureToSha256(signature) ?: continue
                    if (
                        sha256 in allowedSignaturesProd ||
                            (allowDevSigned() && sha256 in allowedSignaturesDev)
                    ) {
                        return
                    }
                }
            } catch (e: PackageManager.NameNotFoundException) {
                Log.e(TAG, "Unable to find package info for '$packageName'.", e)
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error getting package info for '$packageName'.", e)
            }
        }
        throw SecurityException(
            "Access denied. No valid signature found for any of the packages for caller"
        )
    }

    private fun allowDevSigned(): Boolean = Build.TYPE == "userdebug" || Build.TYPE == "eng"

    private fun getSigningInfo(packageInfo: PackageInfo?): SigningInfo? = packageInfo?.signingInfo

    private fun signatureToSha256(signature: Signature): String? {
        val bytes = signature.toByteArray()
        return try {
            val digest = MessageDigest.getInstance("SHA-256").apply { update(bytes) }.digest()
            val hex = StringBuilder(digest.size * 2)
            for (b in digest) {
                hex.append(HEX_DIGITS[(b.toInt() and 0xff) ushr 4])
                hex.append(HEX_DIGITS[b.toInt() and 0x0f])
            }
            hex.toString()
        } catch (e: NoSuchAlgorithmException) {
            Log.e(TAG, "Unable to get SHA-256 digest for signature.", e)
            null
        }
    }

    private companion object {
        const val TAG = "MinModeAccessChecker"
        const val HEX_DIGITS = "0123456789abcdef"
    }
}
