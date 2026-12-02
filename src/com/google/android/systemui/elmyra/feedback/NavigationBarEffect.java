/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.navigationbar.views.NavigationBarView;
import com.android.systemui.shared.system.QuickStepContract;
import com.android.systemui.statusbar.phone.CentralSurfaces;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.ArrayList;
import java.util.List;

/** Forwards the gesture feedback to views of the three-button navigation bar. */
public abstract class NavigationBarEffect
        implements FeedbackEffect, NavigationModeController.ModeChangedListener {
    private final CentralSurfaces mCentralSurfaces;
    private final List<FeedbackEffect> mFeedbackEffects = new ArrayList<>();
    private int mNavMode;

    public NavigationBarEffect(
            CentralSurfaces centralSurfaces, NavigationModeController navigationModeController) {
        mCentralSurfaces = centralSurfaces;
        mNavMode = navigationModeController.addListener(this);
    }

    protected abstract List<FeedbackEffect> findFeedbackEffects(
            NavigationBarView navigationBarView);

    protected abstract boolean isActiveFeedbackEffect(FeedbackEffect effect);

    protected abstract boolean validateFeedbackEffects(List<FeedbackEffect> effects);

    protected final CentralSurfaces getCentralSurfaces() {
        return mCentralSurfaces;
    }

    @Override
    public void onNavigationModeChanged(int mode) {
        mNavMode = mode;
        refreshFeedbackEffects();
    }

    @Override
    public void onProgress(float progress, int stage) {
        refreshFeedbackEffects();
        for (int i = 0; i < mFeedbackEffects.size(); i++) {
            FeedbackEffect effect = mFeedbackEffects.get(i);
            if (isActiveFeedbackEffect(effect)) {
                effect.onProgress(progress, stage);
            }
        }
    }

    @Override
    public void onRelease() {
        refreshFeedbackEffects();
        for (int i = 0; i < mFeedbackEffects.size(); i++) {
            mFeedbackEffects.get(i).onRelease();
        }
    }

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        refreshFeedbackEffects();
        for (int i = 0; i < mFeedbackEffects.size(); i++) {
            mFeedbackEffects.get(i).onResolve(detectionProperties);
        }
    }

    protected void reset() {
        mFeedbackEffects.clear();
    }

    private void refreshFeedbackEffects() {
        NavigationBarView navigationBarView = mCentralSurfaces.getNavigationBarView();
        if (navigationBarView == null || QuickStepContract.isGesturalMode(mNavMode)) {
            reset();
            return;
        }
        if (!validateFeedbackEffects(mFeedbackEffects)) {
            mFeedbackEffects.clear();
        }
        if (mFeedbackEffects.isEmpty()) {
            mFeedbackEffects.addAll(findFeedbackEffects(navigationBarView));
        }
    }
}
