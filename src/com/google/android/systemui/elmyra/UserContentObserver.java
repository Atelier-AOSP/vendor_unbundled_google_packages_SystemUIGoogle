/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.app.ActivityManager;
import android.app.SynchronousUserSwitchObserver;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.RemoteException;
import android.os.UserHandle;
import android.util.Log;

import java.util.function.Consumer;

/** Observes a setting for the current user and re-registers on user switches. */
public final class UserContentObserver extends ContentObserver {
    private static final String TAG = "Elmyra/UserContentObserver";

    private final Context mContext;
    private final Uri mSettingsUri;
    private final Consumer<Uri> mCallback;

    private final SynchronousUserSwitchObserver mUserSwitchCallback =
            new SynchronousUserSwitchObserver() {
                @Override
                public void onUserSwitching(int newUserId) throws RemoteException {
                    updateContentObserver();
                    mCallback.accept(mSettingsUri);
                }
            };

    public UserContentObserver(
            Context context, Uri settingsUri, Consumer<Uri> callback, boolean activate) {
        super(new Handler(context.getMainLooper()));
        mContext = context;
        mSettingsUri = settingsUri;
        mCallback = callback;
        if (activate) {
            activate();
        }
    }

    public void activate() {
        updateContentObserver();
        try {
            ActivityManager.getService().registerUserSwitchObserver(mUserSwitchCallback, TAG);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to register user switch observer", e);
        }
    }

    public void deactivate() {
        mContext.getContentResolver().unregisterContentObserver(this);
        try {
            ActivityManager.getService().unregisterUserSwitchObserver(mUserSwitchCallback);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to unregister user switch observer", e);
        }
    }

    private void updateContentObserver() {
        mContext.getContentResolver().unregisterContentObserver(this);
        mContext.getContentResolver()
                .registerContentObserver(mSettingsUri, false, this, UserHandle.USER_CURRENT);
    }

    @Override
    public void onChange(boolean selfChange, Uri uri) {
        mCallback.accept(uri);
    }
}
