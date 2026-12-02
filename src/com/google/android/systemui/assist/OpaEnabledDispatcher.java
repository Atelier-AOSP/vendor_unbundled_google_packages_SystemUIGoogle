/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.content.Context;
import android.os.UserManager;
import android.view.View;

import com.android.systemui.statusbar.phone.CentralSurfaces;

import dagger.Lazy;

import java.util.ArrayList;

import javax.inject.Inject;

/** Turns the Opa home button animation on or off. */
public class OpaEnabledDispatcher implements OpaEnabledListener {
    private final Lazy<CentralSurfaces> mCentralSurfacesLazy;

    @Inject
    public OpaEnabledDispatcher(Lazy<CentralSurfaces> centralSurfacesLazy) {
        mCentralSurfacesLazy = centralSurfacesLazy;
    }

    @Override
    public void onOpaEnabledReceived(
            Context context,
            boolean isOpaEligible,
            boolean isAgsaAssistant,
            boolean isOpaEnabled,
            boolean isLongPressHomeEnabled) {
        dispatchUnchecked(
                (isLongPressHomeEnabled && isOpaEligible && isAgsaAssistant)
                        || UserManager.isDeviceInDemoMode(context));
    }

    private void dispatchUnchecked(boolean enabled) {
        CentralSurfaces centralSurfaces = mCentralSurfacesLazy.get();
        if (centralSurfaces.getNavigationBarView() == null) {
            return;
        }

        ArrayList<View> buttons = centralSurfaces.getNavigationBarView().getHomeButton().getViews();
        for (int i = 0; i < buttons.size(); i++) {
            ((OpaLayout) buttons.get(i)).setOpaEnabled(enabled);
        }
    }
}
