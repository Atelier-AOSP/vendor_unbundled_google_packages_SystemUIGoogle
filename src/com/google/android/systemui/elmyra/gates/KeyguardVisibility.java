/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.statusbar.policy.KeyguardStateController;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture while the keyguard is showing. */
public final class KeyguardVisibility extends Gate {
    private final KeyguardStateController mKeyguardStateController;
    private final KeyguardStateController.Callback mKeyguardMonitorCallback =
            new KeyguardStateController.Callback() {
                @Override
                public void onKeyguardShowingChanged() {
                    notifyListener();
                }
            };

    @Inject
    public KeyguardVisibility(
            @Main Executor executor, KeyguardStateController keyguardStateController) {
        super(executor);
        mKeyguardStateController = keyguardStateController;
    }

    public boolean isKeyguardShowing() {
        return mKeyguardStateController.isShowing();
    }

    @Override
    protected boolean isBlocked() {
        return isKeyguardShowing();
    }

    @Override
    protected void onActivate() {
        mKeyguardStateController.addCallback(mKeyguardMonitorCallback);
    }

    @Override
    protected void onDeactivate() {
        mKeyguardStateController.removeCallback(mKeyguardMonitorCallback);
    }
}
