/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.backup

import android.app.backup.BlobBackupHelper
import android.content.ContentResolver
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import com.android.systemui.backup.BackupHelper
import com.google.android.systemui.columbus.legacy.ColumbusSettings
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/** Adds the Quick Tap secure settings to SystemUI's backup. */
class BackupHelperGoogle : BackupHelper() {

    override fun onCreate(userHandle: UserHandle, backupDestination: Int) {
        super.onCreate(userHandle, backupDestination)
        addHelper(
            SECURE_SETTINGS_BACKUP_KEY,
            SecureSettingsBackupHelper(
                contentResolver,
                userHandle,
                *SECURE_SETTINGS_INT_KEYS.toTypedArray(),
                *SECURE_SETTINGS_STRING_KEYS.toTypedArray(),
            ),
        )
    }

    class SecureSettingsBackupHelper(
        private val contentResolver: ContentResolver,
        private val userHandle: UserHandle,
        vararg keys: String,
    ) : BlobBackupHelper(BLOB_VERSION, *keys) {

        override fun getBackupPayload(key: String?): ByteArray? {
            if (key in SECURE_SETTINGS_INT_KEYS) {
                val value =
                    try {
                        Settings.Secure.getIntForUser(contentResolver, key, userHandle.identifier)
                    } catch (e: Settings.SettingNotFoundException) {
                        return null
                    }
                return writePayload(key) { writeInt(value) }
            }
            if (key in SECURE_SETTINGS_STRING_KEYS) {
                val value =
                    Settings.Secure.getStringForUser(contentResolver, key, userHandle.identifier)
                        ?: return null
                return writePayload(key) { writeUTF(value) }
            }
            return null
        }

        override fun applyRestoredPayload(key: String?, payload: ByteArray?) {
            if (key in SECURE_SETTINGS_INT_KEYS) {
                if (key.isNullOrEmpty() || payload == null || payload.isEmpty()) return
                val value = readPayload(key, payload) { readInt() } ?: return
                Settings.Secure.putIntForUser(contentResolver, key, value, userHandle.identifier)
            } else if (key in SECURE_SETTINGS_STRING_KEYS) {
                if (key.isNullOrEmpty() || payload == null || payload.isEmpty()) return
                val value = readPayload(key, payload) { readUTF() } ?: return
                Settings.Secure.putStringForUser(contentResolver, key, value, userHandle.identifier)
            }
        }

        private inline fun writePayload(
            key: String?,
            write: DataOutputStream.() -> Unit,
        ): ByteArray? {
            val bytes = ByteArrayOutputStream()
            val out = DataOutputStream(bytes)
            return try {
                out.write()
                bytes.toByteArray()
            } catch (e: IOException) {
                Log.e(BackupHelper.TAG, "Failed to backup $key")
                null
            } finally {
                out.close()
            }
        }

        private inline fun <T> readPayload(
            key: String,
            payload: ByteArray,
            read: DataInputStream.() -> T,
        ): T? {
            val input = DataInputStream(ByteArrayInputStream(payload))
            return try {
                read(input)
            } catch (e: IOException) {
                Log.e(BackupHelper.TAG, "Failed to restore $key")
                null
            } finally {
                input.close()
            }
        }
    }

    private companion object {
        const val SECURE_SETTINGS_BACKUP_KEY = "systemui.google.secure_settings_backup"
        const val BLOB_VERSION = 1

        val SECURE_SETTINGS_INT_KEYS =
            listOf(ColumbusSettings.COLUMBUS_ENABLED, ColumbusSettings.COLUMBUS_LOW_SENSITIVITY)
        val SECURE_SETTINGS_STRING_KEYS =
            listOf(
                ColumbusSettings.COLUMBUS_ACTION,
                ColumbusSettings.COLUMBUS_LAUNCH_APP,
                ColumbusSettings.COLUMBUS_LAUNCH_APP_SHORTCUT,
            )
    }
}
