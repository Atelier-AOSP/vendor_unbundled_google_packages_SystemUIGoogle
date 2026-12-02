/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import com.android.internal.app.AssistUtils
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import java.util.concurrent.Executor
import javax.inject.Inject

/**
 * Tracks whether the Google app reports Assistant as eligible and enabled for the current user, and
 * whether long press home invokes it.
 */
@SysUISingleton
class OpaEnabledReceiver
@Inject
constructor(
    private val context: Context,
    @Main private val fgExecutor: Executor,
    @Background private val bgExecutor: Executor,
    @Background private val bgHandler: Handler,
    private val opaEnabledSettings: OpaEnabledSettings,
) {
    private val contentResolver = context.contentResolver
    private val listeners = mutableListOf<OpaEnabledListener>()
    private var isOpaEligible = false
    private var isAgsaAssistant = false
    private var isOpaEnabled = false
    private var isLongPressHomeEnabled = false

    /** Invocation types the launcher overrides, set by [AssistManagerGoogle]. */
    var assistOverrideInvocationTypes: IntArray? = null

    private val contentObserver =
        object : ContentObserver(Handler(context.mainLooper)) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                updateOpaEnabledState(true, null)
            }
        }

    private val broadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // Stock reads the action per branch and calls equals() on it, so null throws.
                when {
                    intent.action!! == ACTION_OPA_ENABLED ->
                        opaEnabledSettings.setOpaEligible(
                            intent.getBooleanExtra(EXTRA_OPA_ENABLED, false)
                        )
                    intent.action!! == ACTION_OPA_USER_ENABLED ->
                        opaEnabledSettings.setOpaEnabled(
                            intent.getBooleanExtra(EXTRA_OPA_USER_ENABLED, false)
                        )
                }
                updateOpaEnabledState(true, goAsync())
            }
        }

    init {
        updateOpaEnabledState(false, null)
        registerContentObserver()
        registerEnabledReceiver(UserHandle.USER_CURRENT)
    }

    /** Re-registers the observers for [userId]; called by [AssistManagerGoogle]. */
    fun onUserSwitching(userId: Int) {
        updateOpaEnabledState(true, null)
        contentResolver.unregisterContentObserver(contentObserver)
        registerContentObserver()
        context.unregisterReceiver(broadcastReceiver)
        registerEnabledReceiver(userId)
    }

    fun addOpaEnabledListener(listener: OpaEnabledListener) {
        listeners.add(listener)
        listener.onOpaEnabledReceived(
            context,
            isOpaEligible,
            isAgsaAssistant,
            isOpaEnabled,
            isLongPressHomeEnabled,
        )
    }

    fun dispatchOpaEnabledState() {
        Log.i(
            TAG,
            "Dispatching OPA eligble = $isOpaEligible; AGSA = $isAgsaAssistant; " +
                "OPA enabled = $isOpaEnabled",
        )
        listeners.forEach {
            it.onOpaEnabledReceived(
                context,
                isOpaEligible,
                isAgsaAssistant,
                isOpaEnabled,
                isLongPressHomeEnabled,
            )
        }
    }

    private fun updateOpaEnabledState(
        dispatch: Boolean,
        pendingResult: BroadcastReceiver.PendingResult?,
    ) {
        bgExecutor.execute {
            isOpaEligible = opaEnabledSettings.isOpaEligible()
            isAgsaAssistant = opaEnabledSettings.isAgsaAssistant()
            isOpaEnabled = opaEnabledSettings.isOpaEnabled()
            isLongPressHomeEnabled = readLongPressHomeEnabled()
            if (dispatch) {
                fgExecutor.execute { dispatchOpaEnabledState() }
            }
            if (pendingResult != null) {
                fgExecutor.execute { pendingResult.finish() }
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

    private fun registerEnabledReceiver(userId: Int) {
        val user = UserHandle(userId)
        context.registerReceiverAsUser(
            broadcastReceiver,
            user,
            IntentFilter(ACTION_OPA_ENABLED),
            Manifest.permission.CAPTURE_AUDIO_HOTWORD,
            bgHandler,
            Context.RECEIVER_EXPORTED,
        )
        context.registerReceiverAsUser(
            broadcastReceiver,
            user,
            IntentFilter(ACTION_OPA_USER_ENABLED),
            Manifest.permission.CAPTURE_AUDIO_HOTWORD,
            bgHandler,
            Context.RECEIVER_EXPORTED,
        )
    }

    private companion object {
        const val TAG = "OpaEnabledReceiver"
        const val ACTION_OPA_ENABLED = "com.google.android.systemui.OPA_ENABLED"
        const val ACTION_OPA_USER_ENABLED = "com.google.android.systemui.OPA_USER_ENABLED"
        const val EXTRA_OPA_ENABLED = "OPA_ENABLED"
        const val EXTRA_OPA_USER_ENABLED = "OPA_USER_ENABLED"
        val OBSERVED_SETTINGS =
            arrayOf(
                Settings.Secure.ASSISTANT,
                Settings.Secure.ASSIST_LONG_PRESS_HOME_ENABLED,
                Settings.Secure.SEARCH_ALL_ENTRYPOINTS_ENABLED,
            )
    }
}
