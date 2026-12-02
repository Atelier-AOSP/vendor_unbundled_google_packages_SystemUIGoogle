/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.WindowManager;

import com.android.internal.logging.MetricsLogger;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.assist.ui.DefaultUiController;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.navigationbar.NavigationBarController;
import com.android.systemui.topwindoweffects.data.repository.InvocationEffectGestureController;

import com.google.android.systemui.assist.GoogleAssistLogger;

import dagger.Lazy;

import java.util.Optional;

import javax.inject.Inject;

/** The default assistant invocation UI, with the Google invocation lights. */
@SysUISingleton
public class GoogleDefaultUiController extends DefaultUiController {

    @Inject
    GoogleDefaultUiController(
            Context context,
            GoogleAssistLogger googleAssistLogger,
            WindowManager windowManager,
            MetricsLogger metricsLogger,
            Lazy<AssistManager> assistManagerLazy,
            NavigationBarController navigationBarController,
            Optional<InvocationEffectGestureController> optionalInvocationEffectGestureController) {
        super(
                context,
                googleAssistLogger,
                windowManager,
                metricsLogger,
                assistManagerLazy,
                navigationBarController,
                optionalInvocationEffectGestureController);
        setGoogleAssistant(false);
        // Stock adds a second lights view and leaves the one DefaultUiController inflated in
        // place, gone; kept for parity.
        mInvocationLightsView =
                (AssistantInvocationLightsView)
                        LayoutInflater.from(context)
                                .inflate(
                                        com.android.systemui.res.R.layout.invocation_lights,
                                        mRoot,
                                        false);
        mRoot.addView(mInvocationLightsView);
    }

    /** Switches the invocation lights between the Google colors and the nav bar color. */
    public void setGoogleAssistant(boolean isGoogleAssistant) {
        ((AssistantInvocationLightsView) mInvocationLightsView)
                .setGoogleAssistant(isGoogleAssistant);
    }
}
