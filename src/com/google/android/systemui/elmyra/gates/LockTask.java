/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.app.ActivityManager;
import android.util.Log;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shared.system.TaskStackChangeListener;
import com.android.systemui.shared.system.TaskStackChangeListeners;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Blocks the gesture while an app is pinned or in lock task mode. */
public final class LockTask extends Gate {
    private static final String TAG = "Elmyra/LockTask";

    private boolean mIsBlocked;
    private final TaskStackChangeListener mTaskStackListener =
            new TaskStackChangeListener() {
                @Override
                public void onLockTaskModeChanged(int mode) {
                    Log.d(TAG, "Mode: " + mode);
                    mIsBlocked = mode != ActivityManager.LOCK_TASK_MODE_NONE;
                    notifyListener();
                }
            };

    @Inject
    public LockTask(@Main Executor executor) {
        super(executor);
    }

    @Override
    protected boolean isBlocked() {
        return mIsBlocked;
    }

    @Override
    protected void onActivate() {
        TaskStackChangeListeners.getInstance().registerTaskStackListener(mTaskStackListener);
    }

    @Override
    protected void onDeactivate() {
        TaskStackChangeListeners.getInstance().unregisterTaskStackListener(mTaskStackListener);
    }
}
