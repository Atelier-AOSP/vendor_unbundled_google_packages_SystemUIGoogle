/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks;

import android.app.DreamManager;

import com.android.systemui.dagger.qualifiers.SystemUser;
import com.android.systemui.shared.condition.Condition;
import com.android.systemui.shared.condition.Monitor;

import com.google.android.systemui.communal.dock.DockLogger;
import com.google.android.systemui.communal.dock.dagger.DockModule;

import java.util.Set;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;

/**
 * While docked and the timeout-to-dock-user preconditions hold, switches to the dock user after the
 * user-set timeout and starts the dream there.
 */
public class TimeoutToDockUserCallback implements Monitor.Callback {
    private final DreamManager mDreamManager;
    private final UserSwitcher mUserSwitcher;
    private final Set<Condition> mConditions;
    private final Monitor mPreconditionsMonitor;
    private final Provider<Integer> mTimeoutDurationSettingProvider;
    private final DockLogger mLogger;

    private boolean mAllConditionsMet = false;
    private boolean mPreconditionsMet = false;
    private boolean mDocked = false;
    private Monitor.Subscription.Token mSubscriptionToken;
    private Runnable mCancelUserSwitchRunnable;

    private final Monitor.Callback mPreconditionsCallback =
            allConditionsMet -> {
                mPreconditionsMet = allConditionsMet;
                onStateUpdated();
            };

    @Inject
    public TimeoutToDockUserCallback(
            UserSwitcher userSwitcher,
            @Named(DockModule.TIMEOUT_TO_DOCK_USER_CONDITIONS) Set<Condition> conditions,
            @SystemUser Monitor preconditionsMonitor,
            @Named(DockModule.TIMEOUT_TO_DOCK_USER_SETTING_DURATION)
                    Provider<Integer> timeoutDurationSettingProvider,
            DreamManager dreamManager,
            DockLogger logger) {
        mDreamManager = dreamManager;
        mUserSwitcher = userSwitcher;
        mConditions = conditions;
        mPreconditionsMonitor = preconditionsMonitor;
        mTimeoutDurationSettingProvider = timeoutDurationSettingProvider;
        mLogger = logger;
    }

    @Override
    public void onConditionsChanged(boolean allConditionsMet) {
        mDocked = allConditionsMet;
        if (allConditionsMet) {
            mLogger.d("docked, start monitoring preconditions");
            mSubscriptionToken =
                    mPreconditionsMonitor.addSubscription(
                            new Monitor.Subscription.Builder(mPreconditionsCallback)
                                    .addConditions(mConditions)
                                    .build());
        } else if (mSubscriptionToken != null) {
            mLogger.d("undocked, stop monitoring preconditions");
            mPreconditionsMonitor.removeSubscription(mSubscriptionToken);
            mSubscriptionToken = null;
        }
        onStateUpdated();
    }

    private void onStateUpdated() {
        final boolean allConditionsMet = mPreconditionsMet && mDocked;
        if (mAllConditionsMet == allConditionsMet) {
            return;
        }
        mAllConditionsMet = allConditionsMet;

        if (mUserSwitcher.isTargetUserCurrent()) {
            mCancelUserSwitchRunnable = null;
            return;
        }

        if (!mAllConditionsMet) {
            if (mCancelUserSwitchRunnable != null) {
                mLogger.d("canceling timer to switch to dock user");
                mCancelUserSwitchRunnable.run();
                mCancelUserSwitchRunnable = null;
            }
            return;
        }

        if (mCancelUserSwitchRunnable != null) {
            return;
        }

        final int timeoutMs = mTimeoutDurationSettingProvider.get();
        if (timeoutMs <= 0) {
            mLogger.w("timeout user setting is invalid");
            return;
        }

        mLogger.d("starting a timer of " + timeoutMs + " milliseconds to switch to dock user");
        mCancelUserSwitchRunnable =
                mUserSwitcher.switchToTargetUserAfterDelay(
                        timeoutMs,
                        () -> {
                            mLogger.d("switched to dock user");
                            mCancelUserSwitchRunnable = null;
                            mDreamManager.startDream();
                        });
    }
}
