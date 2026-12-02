/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.view.Display;

import com.android.systemui.navigationbar.NavigationBarController;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

import javax.inject.Inject;

/** Undims the navigation bar while the gesture is in use. */
public final class NavUndimEffect implements FeedbackEffect {
    private final NavigationBarController mNavBarController;

    @Inject
    public NavUndimEffect(NavigationBarController navBarController) {
        mNavBarController = navBarController;
    }

    @Override
    public void onProgress(float progress, int stage) {
        mNavBarController.touchAutoDim(Display.DEFAULT_DISPLAY);
    }

    @Override
    public void onRelease() {
        mNavBarController.touchAutoDim(Display.DEFAULT_DISPLAY);
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        mNavBarController.touchAutoDim(Display.DEFAULT_DISPLAY);
    }
}
