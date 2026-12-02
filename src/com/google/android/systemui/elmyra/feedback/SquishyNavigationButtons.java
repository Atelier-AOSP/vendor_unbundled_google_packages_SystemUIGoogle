/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.content.Context;
import android.view.View;

import com.android.systemui.keyguard.KeyguardViewMediator;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.navigationbar.views.NavigationBarView;
import com.android.systemui.statusbar.phone.CentralSurfaces;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.inject.Inject;

/** Squeezes the back and recents buttons as the gesture progresses. */
public final class SquishyNavigationButtons extends NavigationBarEffect {
    private final SquishyViewController mViewController;
    private final KeyguardViewMediator mKeyguardViewMediator;

    @Inject
    public SquishyNavigationButtons(
            Context context,
            KeyguardViewMediator keyguardViewMediator,
            CentralSurfaces centralSurfaces,
            NavigationModeController navigationModeController) {
        super(centralSurfaces, navigationModeController);
        mViewController = new SquishyViewController(context);
        mKeyguardViewMediator = keyguardViewMediator;
    }

    @Override
    protected List<FeedbackEffect> findFeedbackEffects(NavigationBarView navigationBarView) {
        mViewController.clearViews();
        ArrayList<View> backViews = navigationBarView.getBackButton().getViews();
        for (int i = 0; i < backViews.size(); i++) {
            mViewController.addLeftView(backViews.get(i));
        }
        ArrayList<View> recentsViews = navigationBarView.getRecentsButton().getViews();
        for (int i = 0; i < recentsViews.size(); i++) {
            mViewController.addRightView(recentsViews.get(i));
        }
        return Arrays.asList(mViewController);
    }

    @Override
    protected boolean isActiveFeedbackEffect(FeedbackEffect effect) {
        return !mKeyguardViewMediator.isShowingAndNotOccluded();
    }

    @Override
    protected boolean validateFeedbackEffects(List<FeedbackEffect> effects) {
        return mViewController.isAttachedToWindow();
    }

    @Override
    protected void reset() {
        super.reset();
        mViewController.clearViews();
    }
}
