/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell;

import android.content.ContentResolver;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;

import com.android.systemui.dagger.qualifiers.Main;

import com.google.android.systemui.communal.dock.dagger.DockModule;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executor;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;

/** Provides the device name shown as the cast name, and reports changes to it. */
public class MediaShellInfo {
    private final Set<Callback> mCallbacks = new HashSet<>();
    private final ContentObserver mContentObserver =
            new ContentObserver(new Handler()) {
                @Override
                public void onChange(boolean selfChange) {
                    super.onChange(selfChange);
                    mExecutor.execute(() -> {
                        for (Callback callback : mCallbacks) {
                            callback.onNameChanged();
                        }
                    });
                }
            };
    private final ContentResolver mContentResolver;
    private final Uri mNameUri;
    private final Provider<String> mNameProvider;
    private final Executor mExecutor;

    @Inject
    public MediaShellInfo(
            ContentResolver contentResolver,
            @Named(DockModule.DEVICE_NAME_URI) Uri nameUri,
            @Named(DockModule.DEVICE_NAME) Provider<String> nameProvider,
            @Main Executor executor) {
        mContentResolver = contentResolver;
        mNameUri = nameUri;
        mNameProvider = nameProvider;
        mExecutor = executor;
    }

    /** Returns the current device name. */
    public String getName() {
        return mNameProvider.get();
    }

    /** Starts reporting name changes to {@code callback}. */
    public void addCallback(Callback callback) {
        mExecutor.execute(() -> {
            mCallbacks.add(callback);
            if (mCallbacks.size() <= 1) {
                mContentResolver.registerContentObserver(mNameUri, false, mContentObserver);
            }
        });
    }

    /** Stops reporting name changes to {@code callback}. */
    public void removeCallback(Callback callback) {
        mExecutor.execute(() -> {
            mCallbacks.remove(callback);
            if (mCallbacks.isEmpty()) {
                mContentResolver.unregisterContentObserver(mContentObserver);
            }
        });
    }

    /** Callback for device name changes. */
    public interface Callback {
        /** Called on the main executor when the device name changes. */
        void onNameChanged();
    }
}
