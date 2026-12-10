/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.content.ContentResolver;
import android.content.Context;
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

/** Tracks whether the Google app is the current user's assistant and long press home invokes it. */
@SysUISingleton
public class OpaEnabledReceiver {
    private static final String TAG = "OpaEnabledReceiver";

    private final Context mContext;
    private final ContentResolver mContentResolver;
    private final AssistantContentObserver mContentObserver;
    private final Executor mFgExecutor;
    private final Executor mBgExecutor;
    private final OpaEnabledSettings mOpaEnabledSettings;
    private final List<OpaEnabledDispatcher> mListeners = new ArrayList<>();

    private boolean mIsAGSAAssistant;
    private boolean mIsLongPressHomeEnabled;
    @Nullable private int[] mAssistOverrideInvocationTypes;

    @Inject
    public OpaEnabledReceiver(
            Context context,
            @Main Executor fgExecutor,
            @Background Executor bgExecutor,
            OpaEnabledSettings opaEnabledSettings) {
        mContext = context;
        mContentResolver = context.getContentResolver();
        mContentObserver = new AssistantContentObserver(context);
        mFgExecutor = fgExecutor;
        mBgExecutor = bgExecutor;
        mOpaEnabledSettings = opaEnabledSettings;

        updateOpaEnabledState(false);
        registerContentObserver();
    }

    /** Re-registers the observer for the new user; called by {@link AssistManagerGoogle}. */
    public void onUserSwitching() {
        updateOpaEnabledState(true);
        mContentResolver.unregisterContentObserver(mContentObserver);
        registerContentObserver();
    }

    public void addOpaEnabledListener(OpaEnabledDispatcher listener) {
        mListeners.add(listener);
        listener.onOpaEnabledReceived(mContext, mIsAGSAAssistant, mIsLongPressHomeEnabled);
    }

    /** Sets the invocation types the launcher overrides; called by {@link AssistManagerGoogle}. */
    public void setAssistOverrideInvocationTypes(@Nullable int[] invocationTypes) {
        mAssistOverrideInvocationTypes = invocationTypes;
    }

    public void dispatchOpaEnabledState() {
        dispatchOpaEnabledState(mContext);
    }

    private void dispatchOpaEnabledState(Context context) {
        Log.i(TAG, "Dispatching AGSA = " + mIsAGSAAssistant);
        for (int i = 0; i < mListeners.size(); i++) {
            mListeners
                    .get(i)
                    .onOpaEnabledReceived(context, mIsAGSAAssistant, mIsLongPressHomeEnabled);
        }
    }

    private void updateOpaEnabledState(boolean dispatch) {
        mBgExecutor.execute(() -> {
            mIsAGSAAssistant = mOpaEnabledSettings.isAGSAAssistant();
            mIsLongPressHomeEnabled =
                    mOpaEnabledSettings.isLongPressHomeEnabled(isLongPressHomeOverridden());
            if (dispatch) {
                mFgExecutor.execute(() -> dispatchOpaEnabledState(mContext));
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

    @VisibleForTesting
    public ContentObserver getContentObserver() {
        return mContentObserver;
    }

    private class AssistantContentObserver extends ContentObserver {
        AssistantContentObserver(Context context) {
            super(new Handler(context.getMainLooper()));
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            updateOpaEnabledState(true);
        }
    }
}
