/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot

import android.app.Notification
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.provider.DeviceConfig
import android.util.Log
import com.android.internal.config.sysui.SystemUiDeviceConfigFlags
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.log.DebugLogger.debugLog
import com.android.systemui.screenshot.LogConfig.DEBUG_ACTIONS
import com.android.systemui.screenshot.ScreenshotData
import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider
import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider.ScreenshotOp
import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider.ScreenshotOpStatus
import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider.ScreenshotSmartActionType
import com.android.systemui.screenshot.ScreenshotSavedResult
import com.android.systemui.screenshot.SmartActionsReceiver
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// R8 dropped the debugLog messages (DEBUG_ACTIONS is false); the texts below are reconstructed.
/**
 * Requests smart and quick share actions for a screenshot from the provider, off the main thread,
 * and wraps the quick share action for the smart actions receiver.
 */
class SmartActionsProvider
@Inject
constructor(
    private val context: Context,
    @Application private val applicationScope: CoroutineScope,
    @Background private val bgDispatcher: CoroutineDispatcher,
    private val smartActions: ScreenshotNotificationSmartActionsProvider,
) {
    /** Requests the quick share action for [data] and calls [onAction] if there is one. */
    fun requestQuickShare(
        data: ScreenshotData,
        id: String,
        onAction: (Notification.Action) -> Unit,
    ) {
        val bitmap = data.bitmap ?: return
        val component = data.topComponent ?: ComponentName("", "")
        requestQuickShareAction(id, bitmap, component, data.userHandle) { quickShare ->
            onAction(quickShare)
        }
    }

    /** Requests the smart actions for [data], saved as [result]. */
    fun requestSmartActions(
        data: ScreenshotData,
        id: String,
        result: ScreenshotSavedResult,
        onActions: (List<Notification.Action>) -> Unit,
    ) {
        val bitmap = data.bitmap ?: return
        val component = data.topComponent ?: ComponentName("", "")
        requestSmartActionsAsync(
            id,
            bitmap,
            component,
            data.userHandle,
            result.uri,
            ScreenshotSmartActionType.REGULAR_SMART_ACTIONS,
        ) { actions ->
            onActions(actions)
        }
    }

    /** Wraps [quickShare] in a broadcast to [SmartActionsReceiver] for the saved screenshot. */
    fun wrapIntent(
        quickShare: Notification.Action,
        uri: Uri,
        subject: String,
        id: String,
    ): PendingIntent {
        val wrappedIntent =
            Intent(context, SmartActionsReceiver::class.java)
                .putExtra(SmartActionsReceiver.EXTRA_ACTION_INTENT, quickShare.actionIntent)
                .putExtra(
                    SmartActionsReceiver.EXTRA_ACTION_INTENT_FILLIN,
                    createFillInIntent(uri, subject),
                )
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        val actionType =
            quickShare.extras.getString(
                ScreenshotNotificationSmartActionsProvider.ACTION_TYPE,
                ScreenshotNotificationSmartActionsProvider.DEFAULT_ACTION_TYPE,
            )
        // Quick share is only requested when smart actions are enabled.
        wrappedIntent
            .putExtra(SmartActionsReceiver.EXTRA_ACTION_TYPE, actionType)
            .putExtra(SmartActionsReceiver.EXTRA_ID, id)
            .putExtra(SmartActionsReceiver.EXTRA_SMART_ACTIONS_ENABLED, true)
        return PendingIntent.getBroadcast(
            context,
            Random.nextInt(),
            wrappedIntent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createFillInIntent(uri: Uri, subject: String): Intent {
        val fillIn = Intent()
        fillIn.setType("image/png")
        fillIn.putExtra(Intent.EXTRA_STREAM, uri)
        fillIn.putExtra(Intent.EXTRA_SUBJECT, subject)
        // Include the URI in ClipData too so that grantPermission picks it up. setData isn't used
        // because some apps read it as "to:".
        fillIn.clipData =
            ClipData(ClipDescription("content", arrayOf("image/png")), ClipData.Item(uri))
        fillIn.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return fillIn
    }

    private fun requestQuickShareAction(
        id: String,
        image: Bitmap,
        component: ComponentName,
        user: UserHandle,
        timeoutMs: Long = 500,
        onAction: (Notification.Action) -> Unit,
    ) {
        requestSmartActionsAsync(
            id,
            image,
            component,
            user,
            null,
            ScreenshotSmartActionType.QUICK_SHARE_ACTION,
            timeoutMs,
        ) {
            it.firstOrNull()?.let { action -> onAction(action) }
        }
    }

    private fun requestSmartActionsAsync(
        id: String,
        image: Bitmap,
        component: ComponentName,
        user: UserHandle,
        uri: Uri?,
        actionType: ScreenshotSmartActionType,
        timeoutMs: Long = 1000,
        onActions: (List<Notification.Action>) -> Unit,
    ) {
        applicationScope.launch {
            withContext(bgDispatcher) {
                val enabled = isSmartActionsEnabled(user)
                debugLog(DEBUG_ACTIONS) {
                    "requestSmartActions id=$id, uri=$uri, actionType=$actionType, " +
                        "enabled=$enabled, user=$user"
                }
                if (!enabled) {
                    debugLog(DEBUG_ACTIONS) { "Smart actions are disabled, returning empty list." }
                    onActions(listOf())
                    return@withContext
                }
                if (image.config != Bitmap.Config.HARDWARE) {
                    debugLog(DEBUG_ACTIONS) {
                        "Bitmap expected: Hardware, Bitmap found: ${image.config}. " +
                            "Returning empty list."
                    }
                    onActions(listOf())
                    return@withContext
                }

                val startTimeMs = SystemClock.uptimeMillis()
                val smartActionsFuture =
                    try {
                        smartActions.getActions(id, uri, image, component, actionType, user)
                    } catch (e: Throwable) {
                        val waitTimeMs = SystemClock.uptimeMillis() - startTimeMs
                        debugLog(DEBUG_ACTIONS, error = e) {
                            "Failed to get future for screenshot smart actions."
                        }
                        notifyScreenshotOp(
                            id,
                            ScreenshotOp.REQUEST_SMART_ACTIONS,
                            ScreenshotOpStatus.ERROR,
                            waitTimeMs,
                        )
                        onActions(listOf())
                        return@withContext
                    }
                try {
                    val actions = smartActionsFuture.get(timeoutMs, TimeUnit.MILLISECONDS)
                    val waitTimeMs = SystemClock.uptimeMillis() - startTimeMs
                    debugLog(DEBUG_ACTIONS) {
                        "Got ${actions.size} smart actions. Wait time: $waitTimeMs ms, " +
                            "actionType=$actionType"
                    }
                    notifyScreenshotOp(
                        id,
                        ScreenshotOp.WAIT_FOR_SMART_ACTIONS,
                        ScreenshotOpStatus.SUCCESS,
                        waitTimeMs,
                    )
                    onActions(actions)
                } catch (e: Throwable) {
                    val waitTimeMs = SystemClock.uptimeMillis() - startTimeMs
                    debugLog(DEBUG_ACTIONS, error = e) {
                        "Error getting smart actions. Wait time: $waitTimeMs ms, " +
                            "actionType=$actionType"
                    }
                    val status =
                        if (e is TimeoutException) {
                            ScreenshotOpStatus.TIMEOUT
                        } else {
                            ScreenshotOpStatus.ERROR
                        }
                    notifyScreenshotOp(id, ScreenshotOp.WAIT_FOR_SMART_ACTIONS, status, waitTimeMs)
                    onActions(listOf())
                }
            }
        }
    }

    private fun notifyScreenshotOp(
        requestId: String,
        op: ScreenshotOp,
        status: ScreenshotOpStatus,
        durationMs: Long,
    ) {
        debugLog(DEBUG_ACTIONS) { "$requestId: $op $status" }
        try {
            smartActions.notifyOp(requestId, op, status, durationMs)
        } catch (e: Throwable) {
            Log.e(TAG, "Error in notifyScreenshotOp: ", e)
        }
    }

    private fun isSmartActionsEnabled(user: UserHandle): Boolean {
        // Smart actions don't work for cross-user saves yet.
        val savingToOtherUser = user !== Process.myUserHandle()
        val actionsEnabled =
            DeviceConfig.getBoolean(
                DeviceConfig.NAMESPACE_SYSTEMUI,
                SystemUiDeviceConfigFlags.ENABLE_SCREENSHOT_NOTIFICATION_SMART_ACTIONS,
                true,
            )
        return !savingToOtherUser && actionsEnabled
    }

    private companion object {
        const val TAG = "SmartActionsProvider"
    }
}
