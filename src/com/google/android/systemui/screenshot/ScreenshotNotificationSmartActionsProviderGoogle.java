/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.os.UserHandle;
import android.util.Log;

import androidx.annotation.VisibleForTesting;

import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider;

import com.google.android.apps.miphone.aiai.matchmaker.overview.api.generatedv2.FeedbackParcelables;
import com.google.android.apps.miphone.aiai.matchmaker.overview.api.generatedv2.SuggestParcelables;
import com.google.android.apps.miphone.aiai.matchmaker.overview.ui.ContentSuggestionsServiceClient;
import com.google.android.apps.miphone.aiai.matchmaker.overview.ui.ContentSuggestionsServiceWrapper;
import com.google.common.collect.ImmutableMap;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Gets screenshot smart actions from Android System Intelligence and reports feedback to it. */
public class ScreenshotNotificationSmartActionsProviderGoogle
        extends ScreenshotNotificationSmartActionsProvider {
    private static final String TAG = "ScreenshotActionsGoogle";
    private static final String SCREENSHOT_NOTIFICATION_ACTIONS = "ScreenshotNotificationActions";

    private static final ImmutableMap<ScreenshotOp, FeedbackParcelables.ScreenshotOp>
            SCREENSHOT_OP_MAP =
                    ImmutableMap.<ScreenshotOp, FeedbackParcelables.ScreenshotOp>builder()
                            .put(
                                    ScreenshotOp.RETRIEVE_SMART_ACTIONS,
                                    FeedbackParcelables.ScreenshotOp.RETRIEVE_SMART_ACTIONS)
                            .put(
                                    ScreenshotOp.REQUEST_SMART_ACTIONS,
                                    FeedbackParcelables.ScreenshotOp.REQUEST_SMART_ACTIONS)
                            .put(
                                    ScreenshotOp.WAIT_FOR_SMART_ACTIONS,
                                    FeedbackParcelables.ScreenshotOp.WAIT_FOR_SMART_ACTIONS)
                            .build();

    private static final ImmutableMap<ScreenshotOpStatus, FeedbackParcelables.ScreenshotOpStatus>
            SCREENSHOT_OP_STATUS_MAP =
                    ImmutableMap
                            .<ScreenshotOpStatus, FeedbackParcelables.ScreenshotOpStatus>builder()
                            .put(
                                    ScreenshotOpStatus.SUCCESS,
                                    FeedbackParcelables.ScreenshotOpStatus.SUCCESS)
                            .put(
                                    ScreenshotOpStatus.ERROR,
                                    FeedbackParcelables.ScreenshotOpStatus.ERROR)
                            .put(
                                    ScreenshotOpStatus.TIMEOUT,
                                    FeedbackParcelables.ScreenshotOpStatus.TIMEOUT)
                            .build();

    private static final ImmutableMap<ScreenshotSmartActionType, SuggestParcelables.InteractionType>
            SCREENSHOT_INTERACTION_TYPE_MAP =
                    ImmutableMap
                            .<ScreenshotSmartActionType, SuggestParcelables.InteractionType>
                                    builder()
                            .put(
                                    ScreenshotSmartActionType.REGULAR_SMART_ACTIONS,
                                    SuggestParcelables.InteractionType.SCREENSHOT_NOTIFICATION)
                            .put(
                                    ScreenshotSmartActionType.QUICK_SHARE_ACTION,
                                    SuggestParcelables.InteractionType.QUICK_SHARE)
                            .build();

    private final ContentSuggestionsServiceClient mClient;

    public ScreenshotNotificationSmartActionsProviderGoogle(
            Context context, Executor executor, Handler handler) {
        mClient = new ContentSuggestionsServiceClient(context, executor, handler);
    }

    @Override
    public CompletableFuture<List<Notification.Action>> getActions(
            String screenshotId,
            Uri screenshotUri,
            Bitmap bitmap,
            ComponentName componentName,
            ScreenshotSmartActionType actionType,
            UserHandle userHandle) {
        CompletableFuture<List<Notification.Action>> resultFuture = new CompletableFuture<>();
        if (bitmap.getConfig() != Bitmap.Config.HARDWARE) {
            Log.e(
                    TAG,
                    "Bitmap expected: Hardware, Bitmap found: "
                            + bitmap.getConfig()
                            + ". Returning empty list.");
            return CompletableFuture.completedFuture(Collections.emptyList());
        }
        long startTimeMs = SystemClock.uptimeMillis();
        Log.d(TAG, "Calling AiAi to obtain screenshot notification smart actions.");
        mClient.provideScreenshotActions(
                bitmap,
                screenshotUri,
                componentName.getPackageName(),
                componentName.getClassName(),
                userHandle,
                SCREENSHOT_INTERACTION_TYPE_MAP.getOrDefault(
                        actionType, SuggestParcelables.InteractionType.SCREENSHOT_NOTIFICATION),
                new ContentSuggestionsServiceWrapper.BundleCallback() {
                    @Override
                    public void onResult(Bundle bundle) {
                        completeFuture(bundle, resultFuture);
                        long durationMs = SystemClock.uptimeMillis() - startTimeMs;
                        Log.d(
                                TAG,
                                String.format(
                                        "Total time taken to get smart actions: %d ms",
                                        durationMs));
                        notifyOp(
                                screenshotId,
                                ScreenshotOp.RETRIEVE_SMART_ACTIONS,
                                ScreenshotOpStatus.SUCCESS,
                                durationMs);
                    }
                });
        return resultFuture;
    }

    @Override
    public void notifyOp(
            String screenshotId, ScreenshotOp op, ScreenshotOpStatus status, long durationMs) {
        mClient.notifyOp(
                screenshotId,
                SCREENSHOT_OP_MAP.getOrDefault(op, FeedbackParcelables.ScreenshotOp.OP_UNKNOWN),
                SCREENSHOT_OP_STATUS_MAP.getOrDefault(
                        status, FeedbackParcelables.ScreenshotOpStatus.OP_STATUS_UNKNOWN),
                durationMs);
    }

    // Stock's override takes 3 arguments: R8 dropped isSmartAction from the whole method family
    // because SmartActionsReceiver always passes true.
    @Override
    public void notifyAction(
            String screenshotId, String action, boolean isSmartAction, Intent intent) {
        mClient.notifyAction(screenshotId, action, isSmartAction, intent);
    }

    @VisibleForTesting
    void completeFuture(Bundle bundle, CompletableFuture<List<Notification.Action>> future) {
        if (bundle.containsKey(SCREENSHOT_NOTIFICATION_ACTIONS)) {
            future.complete(
                    bundle.getParcelableArrayList(
                            SCREENSHOT_NOTIFICATION_ACTIONS, Notification.Action.class));
        } else {
            future.complete(Collections.emptyList());
        }
    }
}
