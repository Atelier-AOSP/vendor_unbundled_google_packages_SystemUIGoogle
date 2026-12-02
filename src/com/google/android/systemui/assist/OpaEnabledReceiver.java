/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.internal.app.AssistUtils;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/**
 * Tracks whether the Google app reports Assistant as eligible and enabled for the current user, and
 * whether long press home invokes it.
 */
@SysUISingleton
public class OpaEnabledReceiver {
    private static final String TAG = "OpaEnabledReceiver";
    private static final String ACTION_OPA_ENABLED = "com.google.android.systemui.OPA_ENABLED";
    private static final String ACTION_OPA_USER_ENABLED =
            "com.google.android.systemui.OPA_USER_ENABLED";
    private static final String EXTRA_OPA_ENABLED = "OPA_ENABLED";
    private static final String EXTRA_OPA_USER_ENABLED = "OPA_USER_ENABLED";

    private final OpaEnabledBroadcastReceiver mBroadcastReceiver =
            new OpaEnabledBroadcastReceiver();
    private final List<OpaEnabledListener> mListeners = new ArrayList<>();
    private final Context mContext;
    private final ContentResolver mContentResolver;
    private final AssistantContentObserver mContentObserver;
    private final Executor mFgExecutor;
    private final Executor mBgExecutor;
    private final OpaEnabledSettings mOpaEnabledSettings;
    private final Handler mBgHandler;

    private boolean mIsOpaEligible;
    private boolean mIsAGSAAssistant;
    private boolean mIsOpaEnabled;
    private boolean mIsLongPressHomeEnabled;
    @Nullable private int[] mAssistOverrideInvocationTypes;

    @Inject
    public OpaEnabledReceiver(
            Context context,
            @Main Executor fgExecutor,
            @Background Executor bgExecutor,
            @Background Handler bgHandler,
            OpaEnabledSettings opaEnabledSettings) {
        mContext = context;
        mContentResolver = context.getContentResolver();
        mContentObserver = new AssistantContentObserver(context);
        mFgExecutor = fgExecutor;
        mBgExecutor = bgExecutor;
        mOpaEnabledSettings = opaEnabledSettings;
        mBgHandler = bgHandler;

        updateOpaEnabledState(false, null);
        registerContentObserver();
        registerEnabledReceiver(UserHandle.USER_CURRENT);
    }

    /** Re-registers the observers for {@code userId}; called by {@link AssistManagerGoogle}. */
    public void onUserSwitching(int userId) {
        updateOpaEnabledState(true, null);
        mContentResolver.unregisterContentObserver(mContentObserver);
        registerContentObserver();
        mContext.unregisterReceiver(mBroadcastReceiver);
        registerEnabledReceiver(userId);
    }

    public void addOpaEnabledListener(OpaEnabledListener listener) {
        mListeners.add(listener);
        listener.onOpaEnabledReceived(
                mContext, mIsOpaEligible, mIsAGSAAssistant, mIsOpaEnabled, mIsLongPressHomeEnabled);
    }

    /** Sets the invocation types the launcher overrides; called by {@link AssistManagerGoogle}. */
    public void setAssistOverrideInvocationTypes(@Nullable int[] invocationTypes) {
        mAssistOverrideInvocationTypes = invocationTypes;
    }

    public void dispatchOpaEnabledState() {
        dispatchOpaEnabledState(mContext);
    }

    private void dispatchOpaEnabledState(Context context) {
        Log.i(
                TAG,
                "Dispatching OPA eligble = "
                        + mIsOpaEligible
                        + "; AGSA = "
                        + mIsAGSAAssistant
                        + "; OPA enabled = "
                        + mIsOpaEnabled);
        for (int i = 0; i < mListeners.size(); i++) {
            mListeners
                    .get(i)
                    .onOpaEnabledReceived(
                            context,
                            mIsOpaEligible,
                            mIsAGSAAssistant,
                            mIsOpaEnabled,
                            mIsLongPressHomeEnabled);
        }
    }

    private void updateOpaEnabledState(
            boolean dispatch, @Nullable BroadcastReceiver.PendingResult pendingResult) {
        mBgExecutor.execute(() -> {
            mIsOpaEligible = mOpaEnabledSettings.isOpaEligible();
            mIsAGSAAssistant = mOpaEnabledSettings.isAGSAAssistant();
            mIsOpaEnabled = mOpaEnabledSettings.isOpaEnabled();
            mIsLongPressHomeEnabled =
                    mOpaEnabledSettings.isLongPressHomeEnabled(isLongPressHomeOverridden());
            if (dispatch) {
                mFgExecutor.execute(() -> dispatchOpaEnabledState(mContext));
            }
            if (pendingResult != null) {
                mFgExecutor.execute(pendingResult::finish);
            }
        });
    }

    private boolean isLongPressHomeOverridden() {
        return mAssistOverrideInvocationTypes != null
                && Arrays.stream(mAssistOverrideInvocationTypes)
                        .anyMatch(
                                type -> type == AssistUtils.INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS);
    }

    private void registerContentObserver() {
        mContentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ASSISTANT),
                false,
                mContentObserver,
                UserHandle.USER_CURRENT);
        mContentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ASSIST_LONG_PRESS_HOME_ENABLED),
                false,
                mContentObserver,
                UserHandle.USER_CURRENT);
        mContentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.SEARCH_ALL_ENTRYPOINTS_ENABLED),
                false,
                mContentObserver,
                UserHandle.USER_CURRENT);
    }

    private void registerEnabledReceiver(int userId) {
        mContext.registerReceiverAsUser(
                mBroadcastReceiver,
                new UserHandle(userId),
                new IntentFilter(ACTION_OPA_ENABLED),
                Manifest.permission.CAPTURE_AUDIO_HOTWORD,
                mBgHandler,
                Context.RECEIVER_EXPORTED);
        mContext.registerReceiverAsUser(
                mBroadcastReceiver,
                new UserHandle(userId),
                new IntentFilter(ACTION_OPA_USER_ENABLED),
                Manifest.permission.CAPTURE_AUDIO_HOTWORD,
                mBgHandler,
                Context.RECEIVER_EXPORTED);
    }

    @VisibleForTesting
    public BroadcastReceiver getBroadcastReceiver() {
        return mBroadcastReceiver;
    }

    private class AssistantContentObserver extends ContentObserver {
        AssistantContentObserver(Context context) {
            super(new Handler(context.getMainLooper()));
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            updateOpaEnabledState(true, null);
        }
    }

    private class OpaEnabledBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals(ACTION_OPA_ENABLED)) {
                mOpaEnabledSettings.setOpaEligible(
                        intent.getBooleanExtra(EXTRA_OPA_ENABLED, false));
            } else if (intent.getAction().equals(ACTION_OPA_USER_ENABLED)) {
                mOpaEnabledSettings.setOpaEnabled(
                        intent.getBooleanExtra(EXTRA_OPA_USER_ENABLED, false));
            }
            updateOpaEnabledState(true, goAsync());
        }
    }
}
