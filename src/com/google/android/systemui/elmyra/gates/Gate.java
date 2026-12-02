/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import java.util.concurrent.Executor;

/** Condition that can block the Elmyra gesture. */
public abstract class Gate {
    private final Executor mNotifyExecutor;
    private boolean mActive = false;
    private Listener mListener;

    /** Notified when the gate may have changed its blocking state. */
    public interface Listener {
        void onGateChanged(Gate gate);
    }

    public Gate(Executor notifyExecutor) {
        mNotifyExecutor = notifyExecutor;
    }

    public final void activate() {
        if (!mActive) {
            mActive = true;
            onActivate();
        }
    }

    public final void deactivate() {
        if (mActive) {
            mActive = false;
            onDeactivate();
        }
    }

    public final boolean isActive() {
        return mActive;
    }

    /** Returns whether the gate is active and blocks the gesture. */
    public final boolean isBlocking() {
        return mActive && isBlocked();
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    protected final void notifyListener() {
        if (mActive && mListener != null) {
            mNotifyExecutor.execute(() -> {
                if (mListener != null) {
                    mListener.onGateChanged(this);
                }
            });
        }
    }

    protected abstract boolean isBlocked();

    protected abstract void onActivate();

    protected abstract void onDeactivate();

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
