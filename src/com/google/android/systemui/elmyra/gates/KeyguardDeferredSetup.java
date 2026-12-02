/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.settings.SecureSettings;

import com.google.android.systemui.elmyra.UserContentObserver;
import com.google.android.systemui.elmyra.actions.Action;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

/** Blocks the gesture on the keyguard until the deferred gesture setup is complete. */
public final class KeyguardDeferredSetup extends Gate {
    private final List<Action> mExceptions;
    private final KeyguardVisibility mKeyguardGate;
    private final SecureSettings mSecureSettings;
    private final UserContentObserver mSettingsObserver;
    private boolean mDeferredSetupComplete;
    private final Gate.Listener mKeyguardGateListener = gate -> notifyListener();

    /** Creates a gate that the given actions can bypass. */
    @AssistedFactory
    public interface Factory {
        KeyguardDeferredSetup create(Set<Action> exceptions);
    }

    @AssistedInject
    public KeyguardDeferredSetup(
            @Application Context context,
            @Main Executor executor,
            KeyguardVisibility keyguardGate,
            SecureSettings secureSettings,
            @Assisted Set<Action> exceptions) {
        super(executor);
        mSecureSettings = secureSettings;
        mExceptions = new ArrayList<>(exceptions);
        mKeyguardGate = keyguardGate;
        mKeyguardGate.setListener(mKeyguardGateListener);
        mSettingsObserver =
                new UserContentObserver(
                        context,
                        mSecureSettings.getUriFor(Settings.Secure.ASSIST_GESTURE_SETUP_COMPLETE),
                        uri -> updateSetupComplete(),
                        false);
    }

    public boolean isSuwComplete() {
        return mDeferredSetupComplete;
    }

    @Override
    protected boolean isBlocked() {
        for (int i = 0; i < mExceptions.size(); i++) {
            if (mExceptions.get(i).isAvailable()) {
                return false;
            }
        }
        return !mDeferredSetupComplete && mKeyguardGate.isBlocking();
    }

    @Override
    protected void onActivate() {
        mKeyguardGate.activate();
        mDeferredSetupComplete = isDeferredSetupComplete();
        mSettingsObserver.activate();
    }

    @Override
    protected void onDeactivate() {
        mKeyguardGate.deactivate();
        mSettingsObserver.deactivate();
    }

    private boolean isDeferredSetupComplete() {
        return mSecureSettings.getIntForUser(
                        Settings.Secure.ASSIST_GESTURE_SETUP_COMPLETE, 0, UserHandle.USER_CURRENT)
                != 0;
    }

    private void updateSetupComplete() {
        boolean setupComplete = isDeferredSetupComplete();
        if (mDeferredSetupComplete != setupComplete) {
            mDeferredSetupComplete = setupComplete;
            notifyListener();
        }
    }

    @Override
    public String toString() {
        return super.toString() + " [mDeferredSetupComplete -> " + mDeferredSetupComplete + "]";
    }
}
