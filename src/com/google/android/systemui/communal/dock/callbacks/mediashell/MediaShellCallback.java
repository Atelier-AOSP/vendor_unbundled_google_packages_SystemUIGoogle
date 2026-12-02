/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell;

import android.os.IBinder;

import com.android.systemui.dreams.DreamOverlayStatusBarItemsProvider;
import com.android.systemui.shared.condition.Monitor;
import com.android.systemui.util.service.ObservableServiceConnection;
import com.android.systemui.util.service.PersistentConnectionManager;

import com.google.android.systemui.communal.dock.callbacks.mediashell.dagger.MediaShellComponent;

import javax.inject.Inject;

/**
 * Connects to the media shell service while its conditions are met, and shows the cast name in the
 * dream status bar while connected.
 */
public class MediaShellCallback implements Monitor.Callback {
    private final ObservableServiceConnection.Callback<IBinder> mCallback =
            new ObservableServiceConnection.Callback<>() {
                @Override
                public void onConnected(
                        ObservableServiceConnection<IBinder> connection, IBinder proxy) {
                    mDreamOverlayStatusBarItemsProvider.addStatusBarItem(mMediaShellStatusBarItem);
                }

                @Override
                public void onDisconnected(
                        ObservableServiceConnection<IBinder> connection, int reason) {
                    mDreamOverlayStatusBarItemsProvider.removeStatusBarItem(
                            mMediaShellStatusBarItem);
                }
            };

    private final PersistentConnectionManager<IBinder> mConnectionManager;
    private final DreamOverlayStatusBarItemsProvider mDreamOverlayStatusBarItemsProvider;
    private final MediaShellStatusBarItem mMediaShellStatusBarItem;

    @Inject
    public MediaShellCallback(
            MediaShellComponent.Factory componentFactory,
            DreamOverlayStatusBarItemsProvider dreamOverlayStatusBarItemsProvider,
            MediaShellStatusBarItem mediaShellStatusBarItem) {
        mConnectionManager = componentFactory.create().getConnectionManager();
        mDreamOverlayStatusBarItemsProvider = dreamOverlayStatusBarItemsProvider;
        mMediaShellStatusBarItem = mediaShellStatusBarItem;
    }

    @Override
    public void onConditionsChanged(boolean allConditionsMet) {
        if (allConditionsMet) {
            mConnectionManager.addConnectionCallback(mCallback);
            mConnectionManager.start();
        } else {
            mConnectionManager.stop();
            mConnectionManager.removeConnectionCallback(mCallback);
        }
    }
}
