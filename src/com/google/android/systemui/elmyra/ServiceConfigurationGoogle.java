/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import com.google.android.systemui.elmyra.actions.Action;
import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.gates.Gate;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;

/** The gates, actions, feedback effects and sensor that ElmyraService runs with. */
public final class ServiceConfigurationGoogle {
    private final List<Action> mActions;
    private final List<FeedbackEffect> mFeedbackEffects;
    private final List<Gate> mGates;
    private final GestureSensor mGestureSensor;

    @Inject
    public ServiceConfigurationGoogle(
            Set<Gate> gates,
            Set<Action> actions,
            Set<FeedbackEffect> feedbackEffects,
            GestureSensor gestureSensor) {
        mActions = new ArrayList<>(actions);
        mFeedbackEffects = new ArrayList<>(feedbackEffects);
        mGates = new ArrayList<>(gates);
        mGestureSensor = gestureSensor;
    }

    public List<Action> getActions() {
        return mActions;
    }

    public List<FeedbackEffect> getFeedbackEffects() {
        return mFeedbackEffects;
    }

    public List<Gate> getGates() {
        return mGates;
    }

    public GestureSensor getGestureSensor() {
        return mGestureSensor;
    }
}
