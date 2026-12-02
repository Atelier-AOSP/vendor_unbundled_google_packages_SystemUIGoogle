/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks;

import android.app.ActivityManager;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.settings.UserTracker;
import com.android.systemui.util.concurrency.DelayableExecutor;

import com.google.android.systemui.communal.dock.dagger.DockModule;

import javax.inject.Inject;
import javax.inject.Named;

/** Switches to the dock user after a delay. */
public class UserSwitcher {
    private static final String TAG = "UserSwitcher";

    private final DelayableExecutor mExecutor;
    private final ActivityManager mActivityManager;
    private final UserTracker mUserTracker;
    private final int mTargetUserId;

    @Inject
    public UserSwitcher(
            @Background DelayableExecutor executor,
            ActivityManager activityManager,
            UserTracker userTracker,
            @Named(DockModule.DOCK_USER_ID) int targetUserId) {
        mExecutor = executor;
        mActivityManager = activityManager;
        mUserTracker = userTracker;
        mTargetUserId = targetUserId;
    }

    /** Returns whether the dock user is already the current user. */
    public boolean isTargetUserCurrent() {
        return mUserTracker.getUserId() == mTargetUserId;
    }

    /**
     * Switches to the dock user after {@code delayMs}, then runs {@code onSwitchComplete}.
     *
     * @return a runnable that cancels the switch, or {@code null} if the dock user is current.
     */
    @Nullable
    public Runnable switchToTargetUserAfterDelay(long delayMs, Runnable onSwitchComplete) {
        if (isTargetUserCurrent()) {
            return null;
        }
        return mExecutor.executeDelayed(new SwitchUserTask(onSwitchComplete), delayMs);
    }

    private class SwitchUserTask implements Runnable {
        private final UserTracker.Callback mUserTrackerCallback =
                new UserTracker.Callback() {
                    @Override
                    public void onUserChanged(int newUser, @NonNull Context userContext) {
                        if (newUser == mTargetUserId) {
                            mOnSwitchCompleteCallback.run();
                            mUserTracker.removeCallback(this);
                        }
                    }
                };
        private final Runnable mOnSwitchCompleteCallback;

        SwitchUserTask(Runnable onSwitchCompleteCallback) {
            mOnSwitchCompleteCallback = onSwitchCompleteCallback;
        }

        @Override
        public void run() {
            if (isTargetUserCurrent()) {
                return;
            }
            mUserTracker.addCallback(mUserTrackerCallback, mExecutor);
            Log.d(TAG, "switching to user " + mTargetUserId);
            mActivityManager.switchUser(mTargetUserId);
        }
    }
}
