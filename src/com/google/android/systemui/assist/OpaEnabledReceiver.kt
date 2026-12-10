/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.android.internal.app.AssistUtils
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import java.util.concurrent.Executor
import javax.inject.Inject

/** Tracks whether the Google app is the current user's assistant and long press home invokes it. */
@SysUISingleton
class OpaEnabledReceiver
@Inject
constructor(
    private val context: Context,
    @Main private val fgExecutor: Executor,
    @Background private val bgExecutor: Executor,
    private val opaEnabledSettings: OpaEnabledSettings,
) {
    private val contentResolver = context.contentResolver
    private val listeners = mutableListOf<OpaEnabledDispatcher>()
    private var isAgsaAssistant = false
    private var isLongPressHomeEnabled = false

    /** Invocation types the launcher overrides, set by [AssistManagerGoogle]. */
    var assistOverrideInvocationTypes: IntArray? = null

    @VisibleForTesting
    val contentObserver: ContentObserver =
        object : ContentObserver(Handler(context.mainLooper)) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                updateOpaEnabledState(true)
            }
        }

    init {
        updateOpaEnabledState(false)
        registerContentObserver()
    }

    /** Re-registers the observer for the new user; called by [AssistManagerGoogle]. */
    fun onUserSwitching() {
        updateOpaEnabledState(true)
        contentResolver.unregisterContentObserver(contentObserver)
        registerContentObserver()
    }

    fun addOpaEnabledListener(listener: OpaEnabledDispatcher) {
        listeners.add(listener)
        listener.onOpaEnabledReceived(context, isAgsaAssistant, isLongPressHomeEnabled)
    }

    fun dispatchOpaEnabledState() {
        Log.i(TAG, "Dispatching AGSA = $isAgsaAssistant")
        listeners.forEach {
            it.onOpaEnabledReceived(context, isAgsaAssistant, isLongPressHomeEnabled)
        }
    }

    private fun updateOpaEnabledState(dispatch: Boolean) {
        bgExecutor.execute {
            isAgsaAssistant = opaEnabledSettings.isAgsaAssistant()
            isLongPressHomeEnabled = readLongPressHomeEnabled()
            if (dispatch) {
                fgExecutor.execute { dispatchOpaEnabledState() }
            }
        }
    }

    private fun readLongPressHomeEnabled(): Boolean {
        val searchAllEntrypoints =
            assistOverrideInvocationTypes?.any {
                it == AssistUtils.INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS
            } ?: false
        val key: String
        val defaultRes: Int
        if (searchAllEntrypoints) {
            key = Settings.Secure.SEARCH_ALL_ENTRYPOINTS_ENABLED
            defaultRes = com.android.internal.R.bool.config_searchAllEntrypointsEnabledDefault
        } else {
            key = Settings.Secure.ASSIST_LONG_PRESS_HOME_ENABLED
            defaultRes = com.android.internal.R.bool.config_assistLongPressHomeEnabledDefault
        }
        val defaultValue = if (context.resources.getBoolean(defaultRes)) 1 else 0
        return Settings.Secure.getInt(contentResolver, key, defaultValue) != 0
    }

    private fun registerContentObserver() {
        for (key in OBSERVED_SETTINGS) {
            contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(key),
                false,
                contentObserver,
                UserHandle.USER_CURRENT,
            )
        }
    }

    private companion object {
        const val TAG = "OpaEnabledReceiver"
        val OBSERVED_SETTINGS =
            arrayOf(
                Settings.Secure.ASSISTANT,
                Settings.Secure.ASSIST_LONG_PRESS_HOME_ENABLED,
                Settings.Secure.SEARCH_ALL_ENTRYPOINTS_ENABLED,
            )
    }
}
