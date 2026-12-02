/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** Something the Elmyra gesture can trigger. */
public abstract class Action {
    private final Executor mHandler;
    private final List<FeedbackEffect> mFeedbackEffects = new ArrayList<>();
    private Listener mListener;

    /** Notified when the action's availability may have changed. */
    public interface Listener {
        void onActionAvailabilityChanged(Action action);
    }

    public Action(Executor executor, List<FeedbackEffect> feedbackEffects) {
        mHandler = executor;
        if (feedbackEffects != null) {
            mFeedbackEffects.addAll(feedbackEffects);
        }
    }

    public abstract boolean isAvailable();

    public abstract void onTrigger(GestureSensor.DetectionProperties detectionProperties);

    public void onProgress(float progress, int stage) {}

    public void setListener(Listener listener) {
        mListener = listener;
    }

    protected final void notifyListener() {
        if (mListener != null) {
            mHandler.execute(() -> {
                if (mListener != null) {
                    mListener.onActionAvailabilityChanged(this);
                }
            });
        }
        if (!isAvailable()) {
            mHandler.execute(() -> updateFeedbackEffects(0, GestureSensor.STAGE_NONE));
        }
    }

    protected void triggerFeedbackEffects(GestureSensor.DetectionProperties detectionProperties) {
        if (isAvailable()) {
            for (int i = 0; i < mFeedbackEffects.size(); i++) {
                mFeedbackEffects.get(i).onResolve(detectionProperties);
            }
        }
    }

    protected void updateFeedbackEffects(float progress, int stage) {
        if (progress == 0 || stage == GestureSensor.STAGE_NONE) {
            for (int i = 0; i < mFeedbackEffects.size(); i++) {
                mFeedbackEffects.get(i).onRelease();
            }
        } else if (isAvailable()) {
            for (int i = 0; i < mFeedbackEffects.size(); i++) {
                mFeedbackEffects.get(i).onProgress(progress, stage);
            }
        }
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
