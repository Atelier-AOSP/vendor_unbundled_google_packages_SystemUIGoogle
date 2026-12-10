/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.controls.shared

import android.content.pm.PackageInfo
import com.android.systemui.controls.ControlsServiceInfo
import com.android.systemui.controls.shared.PackageSignatureChecker
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

/** Accepts a preferred controls provider only if it is a known Google app and signing key. */
object PackageSignatureCheckerGoogle : PackageSignatureChecker {
    private val signingKeysHashes =
        mapOf(
            "com.google.android.apps.chromecast.app" to
                setOf(
                    "3d7a1223019aa39d9ea0e3436ab7c0896bfb4fb679f4de5fe7c23f326c8f994a",
                    "b94f408ae27df8bb5ab21fee77a44c24350198e5cb34a4acbe01dc8c64a89010",
                )
        )

    override fun isPackageSignatureVerified(packageInfo: PackageInfo): Boolean {
        if (packageInfo === ControlsServiceInfo.dummyPackageInfo) return true
        if (packageInfo === ControlsServiceInfo.errorPackageInfo) return false
        val packageName = packageInfo.packageName
        if (!signingKeysHashes.containsKey(packageName)) return false
        val certificates = packageInfo.signingInfo?.signingCertificateHistory ?: return false
        return certificates
            .mapNotNull { sha256(it.toByteArray()) }
            .any { signingKeysHashes.getValue(packageName).contains(it) }
    }

    private fun sha256(bytes: ByteArray): String? =
        try {
            MessageDigest.getInstance("SHA-256").run {
                update(bytes)
                digest().toHexString()
            }
        } catch (e: NoSuchAlgorithmException) {
            null
        }
}
