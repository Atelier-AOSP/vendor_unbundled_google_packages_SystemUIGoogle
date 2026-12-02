/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.shared.system.QuickStepContract;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture unless gesture navigation is in use. */
public final class NonGesturalNavigation extends Gate {
    private final NavigationModeController mModeController;
    private boolean mCurrentModeIsGestural;
    private final NavigationModeController.ModeChangedListener mModeListener =
            mode -> {
                mCurrentModeIsGestural = QuickStepContract.isGesturalMode(mode);
                notifyListener();
            };

    @Inject
    public NonGesturalNavigation(@Main Executor executor, NavigationModeController modeController) {
        super(executor);
        mModeController = modeController;
    }

    public boolean isCurrentModeGestural() {
        return mCurrentModeIsGestural;
    }

    @Override
    protected boolean isBlocked() {
        return !mCurrentModeIsGestural;
    }

    @Override
    protected void onActivate() {
        mCurrentModeIsGestural =
                QuickStepContract.isGesturalMode(mModeController.addListener(mModeListener));
    }

    @Override
    protected void onDeactivate() {
        mModeController.removeListener(mModeListener);
    }
}
