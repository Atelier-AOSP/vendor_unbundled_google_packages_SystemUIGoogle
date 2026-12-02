/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.view.View;
import android.view.ViewParent;

import com.android.systemui.keyguard.KeyguardViewMediator;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.navigationbar.views.NavigationBarView;
import com.android.systemui.statusbar.phone.CentralSurfaces;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

/** Plays the gesture feedback on the Opa home button. */
public final class OpaHomeButton extends NavigationBarEffect {
    private final KeyguardViewMediator mKeyguardViewMediator;

    @Inject
    public OpaHomeButton(
            KeyguardViewMediator keyguardViewMediator,
            CentralSurfaces centralSurfaces,
            NavigationModeController navigationModeController) {
        super(centralSurfaces, navigationModeController);
        mKeyguardViewMediator = keyguardViewMediator;
    }

    @Override
    protected List<FeedbackEffect> findFeedbackEffects(NavigationBarView navigationBarView) {
        List<FeedbackEffect> effects = new ArrayList<>();
        ArrayList<View> views = navigationBarView.getHomeButton().getViews();
        for (int i = 0; i < views.size(); i++) {
            View view = views.get(i);
            if (view instanceof FeedbackEffect) {
                effects.add((FeedbackEffect) view);
            }
        }
        return effects;
    }

    @Override
    protected boolean isActiveFeedbackEffect(FeedbackEffect effect) {
        if (mKeyguardViewMediator.isShowingAndNotOccluded()) {
            return false;
        }
        View currentView = getCentralSurfaces().getNavigationBarView().getCurrentView();
        for (ViewParent parent = ((View) effect).getParent();
                parent != null;
                parent = parent.getParent()) {
            if (parent.equals(currentView)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean validateFeedbackEffects(List<FeedbackEffect> effects) {
        for (int i = 0; i < effects.size(); i++) {
            if (!((View) effects.get(i)).isAttachedToWindow()) {
                return false;
            }
        }
        return true;
    }
}
