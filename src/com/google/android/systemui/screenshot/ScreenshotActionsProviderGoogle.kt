/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot

import android.app.assist.AssistContent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.util.Log
import androidx.appcompat.content.res.AppCompatResources
import com.android.internal.logging.UiEventLogger
import com.android.systemui.Flags
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.log.DebugLogger.debugLog
import com.android.systemui.res.R as AR
import com.android.systemui.screencapture.record.domain.interactor.ScreenCaptureRecordFeaturesInteractor
import com.android.systemui.screenshot.ActionExecutor
import com.android.systemui.screenshot.ActionIntentCreator
import com.android.systemui.screenshot.LogConfig
import com.android.systemui.screenshot.ScreenshotActionsController
import com.android.systemui.screenshot.ScreenshotActionsProvider
import com.android.systemui.screenshot.ScreenshotData
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_COPY_TAPPED
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_EDIT_TAPPED
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_OPEN_TAPPED
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_PREVIEW_TAPPED
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_SHARE_TAPPED
import com.android.systemui.screenshot.ScreenshotEvent.SCREENSHOT_SMART_ACTION_TAPPED
import com.android.systemui.screenshot.ScreenshotSavedResult
import com.android.systemui.screenshot.ScrollClickCallback
import com.android.systemui.screenshot.ThumbnailObserver
import com.android.systemui.screenshot.ui.viewmodel.ActionButtonAppearance
import com.android.systemui.screenshot.ui.viewmodel.PreviewAction
import com.google.android.apps.pixel.pearl.suggestion.PearlActionClient.AvailabilityStatus
import com.google.android.apps.pixel.pearl.suggestion.PearlActionClientImpl
import com.google.android.systemui.res.R
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Screenshot actions with Pearl (save for later, reminders and suggested actions) and the quick
 * share and smart actions from the screenshot smart actions provider.
 */
class ScreenshotActionsProviderGoogle
@AssistedInject
constructor(
    private val context: Context,
    private val smartActionsProvider: SmartActionsProvider,
    private val uiEventLogger: UiEventLogger,
    thumbnailObserver: ThumbnailObserver,
    @Application private val applicationScope: CoroutineScope,
    private val actionIntentCreator: ActionIntentCreator,
    screenCaptureRecordFeaturesInteractor: ScreenCaptureRecordFeaturesInteractor,
    @Assisted val requestId: UUID,
    @Assisted val request: ScreenshotData,
    @Assisted val actionExecutor: ActionExecutor,
    @Assisted val actionsCallback: ScreenshotActionsController.ActionsCallback,
    private val packageManager: PackageManager,
) : ScreenshotActionsProvider {
    // Stock injects an assisted factory for the client (after uiEventLogger) that passes the same
    // root Context. PearlLib has a plain constructor, so it's built here.
    private val actionClient = PearlActionClientImpl(context, request.userHandle)
    private val isCurrentProfile = request.userHandle == Process.myUserHandle()
    private val pearlEnabled =
        actionClient.getAvailabilityStatus() != AvailabilityStatus.UNAVAILABLE
    // ??? Stock assigns pearlEnabled's value; a condition R8 folded may be missing.
    private val pearlUiEnabled = pearlEnabled
    private var reminderButtonId = -1
    private val requestIdString = String.format("Screenshot_%s", requestId)

    /** Pearl's ID for the saved screenshot: 0 until Pearl answers, -1 if it failed. */
    private var containerId = 0L
    private var addedScrollChip = false
    private var onScrollClick: ScrollClickCallback? = null
    private var pendingAction: (suspend (ScreenshotSavedResult) -> Unit)? = null
    private var result: ScreenshotSavedResult? = null
    private var webUri: Uri? = null

    init {
        (thumbnailObserver as? ThumbnailObserverGoogle)?.pearlEnabled = pearlEnabled
        if (pearlEnabled) {
            applicationScope.launch { actionClient.connect() }
        }

        val previewDescription =
            context.resources.getString(
                if (pearlEnabled) R.string.screenshot_view_description
                else AR.string.screenshot_edit_description
            )
        actionsCallback.providePreviewAction(
            PreviewAction(previewDescription) {
                debugLog(LogConfig.DEBUG_ACTIONS) { "Preview tapped" }
                uiEventLogger.log(SCREENSHOT_PREVIEW_TAPPED, 0, request.packageNameString)
                if (pearlUiEnabled) {
                    onDeferrableActionTapped { result ->
                        val id = containerId
                        if (id != 0L) {
                            actionExecutor.startSharedTransition(
                                if (id == -1L) {
                                    actionIntentCreator.createEdit(result.uri)
                                } else {
                                    actionClient.createScreenshotPreviewIntent(result.uri, id)
                                },
                                result.user,
                                true,
                            )
                        }
                    }
                } else {
                    onDeferrableActionTapped { result ->
                        actionExecutor.startSharedTransition(
                            actionIntentCreator.createEdit(result.uri),
                            result.user,
                            true,
                        )
                    }
                }
            }
        )

        // Stock drops the labels of the share, copy, edit and open chips.
        actionsCallback.provideActionButton(
            ActionButtonAppearance(
                context.getDrawable(AR.drawable.ic_screenshot_share),
                null,
                context.resources.getString(AR.string.screenshot_share_description),
            ),
            showDuringEntrance = true,
        ) {
            debugLog(LogConfig.DEBUG_ACTIONS) { "Share tapped" }
            uiEventLogger.log(SCREENSHOT_SHARE_TAPPED, 0, request.packageNameString)
            onDeferrableActionTapped { result ->
                val uri = webUri
                val shareIntent =
                    if (uri != null) {
                        actionIntentCreator.createShareWithText(
                            result.uri,
                            extraText = uri.toString(),
                        )
                    } else {
                        actionIntentCreator.createShareWithSubject(result.uri, result.subject)
                    }
                actionExecutor.startSharedTransition(shareIntent, result.user, false)
            }
        }

        if (screenCaptureRecordFeaturesInteractor.isLargeScreenScreencaptureEnabled) {
            actionsCallback.provideActionButton(
                ActionButtonAppearance(
                    AppCompatResources.getDrawable(context, AR.drawable.ic_content_copy),
                    null,
                    context.resources.getString(AR.string.screenshot_copy_description),
                ),
                showDuringEntrance = true,
            ) {
                debugLog(LogConfig.DEBUG_ACTIONS) { "Copy tapped" }
                uiEventLogger.log(SCREENSHOT_COPY_TAPPED, 0, request.packageNameString)
                onDeferrableActionTapped { result ->
                    actionExecutor.copyScreenshotToClipboard(result.uri)
                }
            }
        } else {
            actionsCallback.provideActionButton(
                ActionButtonAppearance(
                    AppCompatResources.getDrawable(context, AR.drawable.ic_screenshot_edit),
                    null,
                    context.resources.getString(AR.string.screenshot_edit_description),
                ),
                showDuringEntrance = true,
            ) {
                debugLog(LogConfig.DEBUG_ACTIONS) { "Edit tapped" }
                uiEventLogger.log(SCREENSHOT_EDIT_TAPPED, 0, request.packageNameString)
                onDeferrableActionTapped { result ->
                    actionExecutor.startSharedTransition(
                        actionIntentCreator.createEdit(result.uri),
                        result.user,
                        true,
                    )
                }
            }
        }

        if (
            screenCaptureRecordFeaturesInteractor.isLargeScreenScreencaptureEnabled &&
                shouldShowOpenButton()
        ) {
            actionsCallback.provideActionButton(
                ActionButtonAppearance(
                    context.getDrawable(AR.drawable.ic_screen_capture_folder),
                    null,
                    context.resources.getString(AR.string.screenshot_open_in_folder_description),
                ),
                showDuringEntrance = true,
            ) {
                debugLog(LogConfig.DEBUG_ACTIONS) { "Open tapped" }
                uiEventLogger.log(SCREENSHOT_OPEN_TAPPED, 0, request.packageNameString)
                onDeferrableActionTapped { result ->
                    val intent = actionIntentCreator.createOpenInFiles(result.uri)
                    if (intent != null) {
                        actionExecutor.startSharedTransition(intent, result.user, false)
                    } else {
                        Log.e(TAG, "Failed to create Intent for mediaStoreUri: ${result.uri} ")
                    }
                }
            }
        }

        if (pearlEnabled) {
            val (icon, description) = actionClient.getReminderButtonAppearance()
            reminderButtonId =
                actionsCallback.provideActionButton(
                    // ??? Stock passes customBackground explicitly; R8 folded the value to null.
                    ActionButtonAppearance(icon, null, description, customBackground = null),
                    showDuringEntrance = true,
                ) {
                    if (containerId != -1L) {
                        onDeferrableActionTapped { result ->
                            actionExecutor.startSharedTransition(
                                actionClient.createAddReminderIntent(containerId),
                                result.user,
                                true,
                            )
                        }
                    }
                }
        }

        if (isCurrentProfile) {
            smartActionsProvider.requestQuickShare(request, requestIdString) { quickShare ->
                if (quickShare.actionIntent.isImmutable) {
                    Log.w(TAG, "Received immutable quick share pending intent; ignoring")
                } else {
                    actionsCallback.provideActionButton(
                        ActionButtonAppearance(
                            quickShare.getIcon().loadDrawable(context),
                            quickShare.title,
                            quickShare.title,
                            tint = false,
                        ),
                        showDuringEntrance = true,
                    ) {
                        // ??? R8 dropped the message (DEBUG_ACTIONS is false).
                        debugLog(LogConfig.DEBUG_ACTIONS) { "Quick share tapped" }
                        onDeferrableActionTapped { result ->
                            uiEventLogger.log(
                                SCREENSHOT_SMART_ACTION_TAPPED,
                                0,
                                request.packageNameString,
                            )
                            val pendingIntentWithUri =
                                smartActionsProvider.wrapIntent(
                                    quickShare,
                                    result.uri,
                                    result.subject,
                                    requestIdString,
                                )
                            actionExecutor.sendPendingIntent(pendingIntentWithUri)
                        }
                    }
                }
            }
        }
    }

    override fun onScrollChipReady(onClick: ScrollClickCallback) {
        onScrollClick = onClick
        if (!addedScrollChip) {
            actionsCallback.provideActionButton(
                ActionButtonAppearance(
                    context.getDrawable(AR.drawable.ic_screenshot_scroll),
                    null,
                    context.resources.getString(AR.string.screenshot_scroll_label),
                ),
                showDuringEntrance = true,
            ) {
                if (Flags.deleteAfterScrollCapture()) {
                    onDeferrableActionTapped { result -> onScrollClick?.invoke(result.uri) }
                } else {
                    onScrollClick?.invoke(Uri.EMPTY)
                }
            }
            addedScrollChip = true
        }
    }

    override fun onScrollChipInvalidated() {
        onScrollClick = null
    }

    override fun setCompletedScreenshot(result: ScreenshotSavedResult) {
        if (this.result != null) {
            Log.e(TAG, "Got a second completed screenshot for existing request!")
            return
        }
        this.result = result
        if (pearlEnabled) {
            mayContainerAndScreenshotUriReady()
        }
        pendingAction?.also { applicationScope.launch { it.invoke(result) } }
        if (isCurrentProfile) {
            smartActionsProvider.requestSmartActions(request, requestIdString, result) { actions ->
                actions.forEach { action ->
                    actionsCallback.provideActionButton(
                        ActionButtonAppearance(
                            action.getIcon().loadDrawable(context),
                            action.title,
                            action.title,
                            tint = false,
                        ),
                        showDuringEntrance = true,
                    ) {
                        actionExecutor.sendPendingIntent(action.actionIntent)
                    }
                }
            }
        }
    }

    override fun onAssistContent(assistContent: AssistContent?) {
        webUri = assistContent?.webUri
        if (pearlEnabled) {
            // ??? R8 dropped the message (DEBUG_ACTIONS is false).
            debugLog(LogConfig.DEBUG_ACTIONS) { "Sending screenshot to Pearl" }
            applicationScope.launch {
                actionClient.saveScreenshotAndProvideActions(
                    requireNotNull(request.bitmap),
                    request.topComponent,
                    assistContent,
                    request.source,
                    request.taskId,
                    onSaved = { containerId ->
                        this@ScreenshotActionsProviderGoogle.containerId = containerId
                        if (containerId != -1L) {
                            mayContainerAndScreenshotUriReady()
                        } else {
                            actionsCallback.updateActionButtonVisibility(reminderButtonId, false)
                        }
                    },
                    onNewActions = { actions ->
                        actions.forEach { action ->
                            actionsCallback.provideActionButton(
                                ActionButtonAppearance(
                                    BitmapDrawable(context.resources, action.icon),
                                    action.label,
                                    action.description,
                                    action.tint,
                                ),
                                showDuringEntrance = true,
                            ) {
                                actionExecutor.sendPendingIntent(action.action)
                            }
                        }
                    },
                )
            }
        }
    }

    /** Hands the saved screenshot's URI to Pearl once both it and the container ID are known. */
    private fun mayContainerAndScreenshotUriReady() {
        val result = result ?: return
        // Stock only skips the unset ID here, so a failed (-1) container still gets the URI.
        if (containerId != 0L) {
            actionClient.onScreenshotUriReady(containerId, result.uri)
        }
    }

    private fun onDeferrableActionTapped(onResult: suspend (ScreenshotSavedResult) -> Unit) {
        result?.let { applicationScope.launch { onResult.invoke(it) } }
            ?: run { pendingAction = onResult }
    }

    private fun shouldShowOpenButton(): Boolean {
        val filesIntent = Intent(Intent.ACTION_VIEW)
        filesIntent.setType(DocumentsContract.Document.MIME_TYPE_DIR)
        filesIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        filesIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        filesIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return packageManager.resolveActivity(filesIntent, 0) != null
    }

    @AssistedFactory
    interface Factory : ScreenshotActionsProvider.Factory {
        override fun create(
            requestId: UUID,
            request: ScreenshotData,
            actionExecutor: ActionExecutor,
            actionsCallback: ScreenshotActionsController.ActionsCallback,
        ): ScreenshotActionsProviderGoogle
    }

    private companion object {
        const val TAG = "ScreenshotActionsPrvdr"
    }
}
