/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.android.systemui.application.ContentProviderContextAvailableCallback
import com.android.systemui.application.ContentProviderContextInitializer
import com.google.android.systemui.res.R
import javax.inject.Inject

/** Lets the signed minmode client read and write [MinModeState]. */
class MinModeProvider : ContentProvider(), ContentProviderContextInitializer {
    @Inject lateinit var accessChecker: MinModeAccessChecker
    @Inject lateinit var minModeStateDataSource: MinModeStateDataSource

    private lateinit var authority: String
    private lateinit var uriMatcher: UriMatcher
    private var contextAvailableCallback: ContentProviderContextAvailableCallback? = null
    private var currentClientBinder: IBinder? = null
    private var lastAccessCheck: AccessCacheKey? = null

    private val deathRecipient = IBinder.DeathRecipient {
        Log.d(TAG, "Death recipient binderDied")
        synchronized(minModeStateDataSource) {
            Log.d(TAG, "Death recipient binderDied synchronized")
            if (minModeStateDataSource.minModeStateFlow.value.minModeOn) {
                Log.d(TAG, "Death recipient binderDied -> resetting the minmode state")
                minModeStateDataSource.minModeStateFlow.value = MinModeState()
            }
        }
    }

    private var currentState: MinModeState
        get() = minModeStateDataSource.minModeStateFlow.value
        set(value) {
            minModeStateDataSource.minModeStateFlow.value = value
        }

    override fun attachInfo(context: Context?, info: ProviderInfo?) {
        contextAvailableCallback?.onContextAvailable(checkNotNull(context))
        super.attachInfo(context, info)
    }

    override fun setContextAvailableCallback(callback: ContentProviderContextAvailableCallback) {
        contextAvailableCallback = callback
    }

    override fun onCreate(): Boolean {
        val authority = context?.getString(R.string.minmode_provider_authority) ?: return false
        initWithAuthority(authority)
        return true
    }

    private fun initWithAuthority(authority: String) {
        this.authority = authority
        uriMatcher =
            UriMatcher(UriMatcher.NO_MATCH).apply {
                MinModeEnum.entries.forEach { addURI(authority, it.path, it.value) }
            }
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        checkAccess(isWrite = true)
        if (method != METHOD_SET_BINDER) {
            Log.e(TAG, "Unsupported method: $method")
            return response(false)
        }
        val binder = extras?.getBinder(EXTRA_BINDER)
        if (binder == null) {
            Log.e(TAG, "setBinder: Client binder not provided.")
            return response(false)
        }
        if (currentClientBinder != binder) {
            currentClientBinder?.unlinkToDeath(deathRecipient, 0)
            try {
                binder.linkToDeath(deathRecipient, 0)
                currentClientBinder = binder
                Log.d(TAG, "Linked death recipient for new client")
            } catch (e: RemoteException) {
                Log.e(TAG, "Failed to link to death (process might be already dead)", e)
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error linking to death", e)
            }
        }
        return response(true)
    }

    override fun getType(uri: Uri): String? {
        checkAccess(isWrite = false)
        val path = MinModeEnum.fromInt(uriMatcher.match(uri))?.path ?: return null
        return "${ContentResolver.CURSOR_ITEM_BASE_TYPE}/$path"
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        checkAccess(isWrite = false)
        val entry = MinModeEnum.fromInt(uriMatcher.match(uri)) ?: return null
        val state = currentState
        val value: Any =
            when (entry) {
                MinModeEnum.MINMODE_ON -> if (state.minModeOn) 1 else 0
                MinModeEnum.MINMODE_ACTIVITY -> state.minModeActivity
                MinModeEnum.MINMODE_PACKAGE -> state.minModePackage
                MinModeEnum.MAIN_ACTIVITY -> state.mainActivity
                MinModeEnum.MAIN_PACKAGE -> state.mainPackage
                MinModeEnum.MINMODE_FORCE_EXIT -> if (state.minModeForceExit) 1 else 0
                MinModeEnum.MINMODE_VERSION -> PROVIDER_VERSION
            }
        return MatrixCursor(arrayOf(entry.path)).apply { addRow(arrayOf(value)) }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        checkAccess(isWrite = true)
        throw UnsupportedOperationException("Not implemented")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        checkAccess(isWrite = true)
        throw UnsupportedOperationException("Not implemented")
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        checkAccess(isWrite = true)
        val entry = MinModeEnum.fromInt(uriMatcher.match(uri)) ?: return 0
        if (values == null) return 0
        val path = entry.path
        return when (entry) {
            MinModeEnum.MINMODE_ON ->
                updateInt(values, path, if (currentState.minModeOn) 1 else 0) {
                    currentState.copy(minModeOn = it != 0, minModeForceExit = false)
                }
            MinModeEnum.MINMODE_ACTIVITY ->
                updateString(values, path, currentState.minModeActivity) {
                    currentState.copy(minModeActivity = it)
                }
            MinModeEnum.MINMODE_PACKAGE ->
                updateString(values, path, currentState.minModePackage) {
                    currentState.copy(minModePackage = it)
                }
            MinModeEnum.MAIN_ACTIVITY ->
                updateString(values, path, currentState.mainActivity) {
                    currentState.copy(mainActivity = it)
                }
            MinModeEnum.MAIN_PACKAGE ->
                updateString(values, path, currentState.mainPackage) {
                    currentState.copy(mainPackage = it)
                }
            MinModeEnum.MINMODE_FORCE_EXIT ->
                updateInt(values, path, if (currentState.minModeForceExit) 1 else 0) {
                    if (it != 0) {
                        MinModeState(minModeForceExit = true)
                    } else {
                        currentState.copy(minModeForceExit = false)
                    }
                }
            MinModeEnum.MINMODE_VERSION -> 0
        }
    }

    private inline fun updateInt(
        values: ContentValues,
        path: String,
        current: Int,
        newState: (Int) -> MinModeState,
    ): Int {
        val value = values.get(path) as? Int ?: return 0
        if (value == current) return 0
        currentState = newState(value)
        notifyChange(path)
        return 1
    }

    private inline fun updateString(
        values: ContentValues,
        path: String,
        current: String,
        newState: (String) -> MinModeState,
    ): Int {
        val value = values.get(path) as? String ?: return 0
        if (value == current) return 0
        currentState = newState(value)
        notifyChange(path)
        return 1
    }

    private fun notifyChange(path: String) {
        context?.contentResolver?.notifyChange(Uri.parse("content://$authority/$path"), null)
    }

    private fun checkAccess(isWrite: Boolean) {
        val accessCacheKey = AccessCacheKey(Binder.getCallingUid(), isWrite)
        if (lastAccessCheck == accessCacheKey) return
        accessChecker.checkAccess(accessCacheKey.uid, isWrite)
        lastAccessCheck = accessCacheKey
    }

    private fun response(success: Boolean) = Bundle().apply { putBoolean(EXTRA_RESPONSE, success) }

    private data class AccessCacheKey(val uid: Int, val isWrite: Boolean)

    private companion object {
        const val TAG = "MinModeProvider"
        const val METHOD_SET_BINDER = "setBinder"
        const val EXTRA_BINDER = "minmode_binder"
        const val EXTRA_RESPONSE = "minmode_response"
        const val PROVIDER_VERSION = 1
    }
}
