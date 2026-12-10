/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell;

import android.view.View;

import com.android.systemui.dreams.DreamOverlayStatusBarItemsProvider;

import com.google.android.systemui.communal.dock.dagger.DockModule;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;

/** Dream status bar item that shows the cast name. */
public class MediaShellStatusBarItem implements DreamOverlayStatusBarItemsProvider.StatusBarItem {
    private final Provider<MediaShellStatusBarView> mStatusBarViewProvider;

    @Inject
    public MediaShellStatusBarItem(
            @Named(DockModule.STATUS_BAR_ITEM_VIEW)
                    Provider<MediaShellStatusBarView> statusBarViewProvider) {
        mStatusBarViewProvider = statusBarViewProvider;
    }

    @Override
    public View getView() {
        return mStatusBarViewProvider.get();
    }
}
