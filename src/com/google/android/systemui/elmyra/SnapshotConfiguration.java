/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.content.Context;

import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.res.R;

import javax.inject.Inject;

/** How many gesture snapshots to keep and when to request them. */
@SysUISingleton
public final class SnapshotConfiguration {
    private final int mCompleteGestures;
    private final int mIncompleteGestures;
    private final int mSnapshotDelayAfterGesture;

    @Inject
    public SnapshotConfiguration(Context context) {
        mCompleteGestures =
                context.getResources().getInteger(R.integer.elmyra_snapshot_logger_gesture_size);
        mIncompleteGestures =
                context.getResources()
                        .getInteger(R.integer.elmyra_snapshot_logger_incomplete_gesture_size);
        mSnapshotDelayAfterGesture =
                context.getResources().getInteger(R.integer.elmyra_snapshot_gesture_delay_ms);
    }

    public int getCompleteGestures() {
        return mCompleteGestures;
    }

    public int getIncompleteGestures() {
        return mIncompleteGestures;
    }

    public int getSnapshotDelay() {
        return mSnapshotDelayAfterGesture;
    }
}
