/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import com.android.systemui.util.concurrency.DelayableExecutor;

/** Gate that blocks for a fixed time after {@link #block()}. */
public abstract class TransientGate extends Gate {
    private final DelayableExecutor mExecutor;
    private final long mBlockDuration;
    private final Runnable mResetGate =
            () -> {
                mIsBlocking = false;
                notifyListener();
            };
    private Runnable mCancelReset;
    private boolean mIsBlocking;

    public TransientGate(DelayableExecutor executor, long blockDuration) {
        super(executor);
        mBlockDuration = blockDuration;
        mExecutor = executor;
    }

    protected final void block() {
        mIsBlocking = true;
        notifyListener();
        if (mCancelReset != null) {
            mCancelReset.run();
            mCancelReset = null;
        }
        mCancelReset = mExecutor.executeDelayed(mResetGate, mBlockDuration);
    }

    @Override
    protected final boolean isBlocked() {
        return mIsBlocking;
    }
}
