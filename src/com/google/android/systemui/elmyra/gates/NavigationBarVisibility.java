/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.app.StatusBarManager;
import android.content.Context;

import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.statusbar.CommandQueue;

import com.google.android.systemui.assist.AssistManagerGoogle;
import com.google.android.systemui.elmyra.ElmyraModule;
import com.google.android.systemui.elmyra.actions.Action;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import javax.inject.Inject;
import javax.inject.Named;

/** Blocks the gesture while the navigation bar is hidden (full screen apps). */
public final class NavigationBarVisibility extends Gate {
    private final AssistManagerGoogle mAssistManager;
    private final List<Action> mExceptions;
    private final KeyguardVisibility mKeyguardGate;
    private final NonGesturalNavigation mNavigationModeGate;
    private final int mDisplayId;
    private boolean mIsKeyguardShowing;
    private boolean mIsNavigationGestural;
    private boolean mIsNavigationHidden = false;

    private final CommandQueue.Callbacks mCommandQueueCallbacks =
            new CommandQueue.Callbacks() {
                @Override
                public void setWindowState(int displayId, int window, int state) {
                    if (mDisplayId != displayId
                            || window != StatusBarManager.WINDOW_NAVIGATION_BAR) {
                        return;
                    }
                    boolean isNavigationHidden = state != StatusBarManager.WINDOW_STATE_SHOWING;
                    if (isNavigationHidden != mIsNavigationHidden) {
                        mIsNavigationHidden = isNavigationHidden;
                        notifyListener();
                    }
                }
            };

    private final Gate.Listener mGateListener =
            new Gate.Listener() {
                @Override
                public void onGateChanged(Gate gate) {
                    if (gate.equals(mKeyguardGate)) {
                        mIsKeyguardShowing = mKeyguardGate.isKeyguardShowing();
                    } else if (gate.equals(mNavigationModeGate)) {
                        mIsNavigationGestural = mNavigationModeGate.isCurrentModeGestural();
                    }
                }
            };

    @Inject
    public NavigationBarVisibility(
            @Application Context context,
            @Main Executor executor,
            CommandQueue commandQueue,
            AssistManagerGoogle assistManager,
            KeyguardVisibility keyguardGate,
            NonGesturalNavigation navigationModeGate,
            @Named(ElmyraModule.FULL_SCREEN_ACTIONS) Set<Action> exceptions) {
        super(executor);
        mExceptions = new ArrayList<>(exceptions);
        commandQueue.addCallback(mCommandQueueCallbacks);
        mDisplayId = context.getDisplayId();
        mAssistManager = assistManager;
        mKeyguardGate = keyguardGate;
        mKeyguardGate.setListener(mGateListener);
        mNavigationModeGate = navigationModeGate;
        mNavigationModeGate.setListener(mGateListener);
    }

    @Override
    protected boolean isBlocked() {
        if (mIsKeyguardShowing) {
            return false;
        }
        if (mIsNavigationGestural && mAssistManager.isActiveAssistantNga()) {
            return false;
        }
        for (int i = 0; i < mExceptions.size(); i++) {
            if (mExceptions.get(i).isAvailable()) {
                return false;
            }
        }
        return mIsNavigationHidden;
    }

    @Override
    protected void onActivate() {
        mKeyguardGate.activate();
        mIsKeyguardShowing = mKeyguardGate.isKeyguardShowing();
        mNavigationModeGate.activate();
        mIsNavigationGestural = mNavigationModeGate.isCurrentModeGestural();
    }

    @Override
    protected void onDeactivate() {
        mNavigationModeGate.deactivate();
        mIsNavigationGestural = mNavigationModeGate.isCurrentModeGestural();
        mKeyguardGate.deactivate();
        mIsKeyguardShowing = mKeyguardGate.isKeyguardShowing();
    }

    @Override
    public String toString() {
        return super.toString()
                + " [mIsNavigationHidden -> "
                + mIsNavigationHidden
                + "; mExceptions -> "
                + mExceptions
                + "; mIsNavigationGestural -> "
                + mIsNavigationGestural
                + "; isActiveAssistantNga() -> "
                + mAssistManager.isActiveAssistantNga()
                + "]";
    }
}
