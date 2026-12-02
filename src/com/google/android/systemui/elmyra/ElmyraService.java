/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.content.Context;
import android.metrics.LogMaker;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import com.android.internal.logging.MetricsLogger;
import com.android.internal.logging.UiEventLogger;
import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.systemui.Dumpable;

import com.google.android.systemui.elmyra.actions.Action;
import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.gates.Gate;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/** Runs the Active Edge (squeeze) gesture: gates the sensor and triggers the active action. */
public final class ElmyraService implements Dumpable {
    private static final String TAG = "Elmyra/ElmyraService";
    private static final long WAKE_LOCK_TIMEOUT_MS = 2000;
    // ASSIST_GESTURE_TRIGGERED subtypes, as documented in metrics_constants.proto.
    private static final int SUBTYPE_SCREEN_ON = 1;
    private static final int SUBTYPE_SCREEN_OFF = 2;
    private static final int SUBTYPE_AP_SUSPENDED = 3;

    private final MetricsLogger mLogger;
    private final UiEventLogger mUiEventLogger;
    private final PowerManager mPowerManager;
    private final PowerManager.WakeLock mWakeLock;
    private final List<Action> mActions;
    private final List<FeedbackEffect> mFeedbackEffects;
    private final List<Gate> mGates;
    private final GestureSensor mGestureSensor;
    private Action mLastActiveAction;
    private long mLastPrimedGesture;
    private int mLastStage;

    private final Action.Listener mActionListener = action -> updateSensorListener();

    private final Gate.Listener mGateListener = gate -> updateSensorListener();

    private final GestureSensor.Listener mGestureListener =
            new GestureSensor.Listener() {
                @Override
                public void onGestureProgress(float progress, int stage) {
                    Action activeAction = updateActiveAction();
                    if (activeAction != null) {
                        activeAction.onProgress(progress, stage);
                        for (int i = 0; i < mFeedbackEffects.size(); i++) {
                            mFeedbackEffects.get(i).onProgress(progress, stage);
                        }
                    }
                    if (stage != mLastStage) {
                        long now = SystemClock.uptimeMillis();
                        if (stage == GestureSensor.STAGE_PRIMED) {
                            mUiEventLogger.log(ElmyraEvent.ELMYRA_PRIMED);
                            mLogger.action(MetricsEvent.ASSIST_GESTURE_PRIMED);
                            mLastPrimedGesture = now;
                        } else if (stage == GestureSensor.STAGE_NONE && mLastPrimedGesture != 0) {
                            mUiEventLogger.log(ElmyraEvent.ELMYRA_RELEASED);
                            mLogger.write(
                                    new LogMaker(MetricsEvent.ASSIST_GESTURE_RELEASED)
                                            .setType(MetricsEvent.TYPE_ACTION)
                                            .setLatency(now - mLastPrimedGesture));
                        }
                        mLastStage = stage;
                    }
                }

                @Override
                public void onGestureDetected(
                        GestureSensor.DetectionProperties detectionProperties) {
                    mWakeLock.acquire(WAKE_LOCK_TIMEOUT_MS);
                    boolean isInteractive = mPowerManager.isInteractive();
                    boolean hostSuspended =
                            detectionProperties != null && detectionProperties.isHostSuspended();
                    int subtype;
                    if (hostSuspended) {
                        subtype = SUBTYPE_AP_SUSPENDED;
                    } else if (!isInteractive) {
                        subtype = SUBTYPE_SCREEN_OFF;
                    } else {
                        subtype = SUBTYPE_SCREEN_ON;
                    }
                    LogMaker logMaker =
                            new LogMaker(MetricsEvent.ASSIST_GESTURE_TRIGGERED)
                                    .setType(MetricsEvent.TYPE_ACTION)
                                    .setSubtype(subtype)
                                    .setLatency(
                                            isInteractive
                                                    ? SystemClock.uptimeMillis()
                                                            - mLastPrimedGesture
                                                    : 0);
                    mLastPrimedGesture = 0;
                    Action activeAction = updateActiveAction();
                    if (activeAction != null) {
                        Log.i(TAG, "Triggering " + activeAction);
                        activeAction.onTrigger(detectionProperties);
                        for (int i = 0; i < mFeedbackEffects.size(); i++) {
                            mFeedbackEffects.get(i).onResolve(detectionProperties);
                        }
                        logMaker.setPackageName(activeAction.getClass().getName());
                    }
                    ElmyraEvent event;
                    if (hostSuspended) {
                        event = ElmyraEvent.ELMYRA_TRIGGERED_AP_SUSPENDED;
                    } else if (!isInteractive) {
                        event = ElmyraEvent.ELMYRA_TRIGGERED_SCREEN_OFF;
                    } else {
                        event = ElmyraEvent.ELMYRA_TRIGGERED_SCREEN_ON;
                    }
                    mUiEventLogger.log(event);
                    mLogger.write(logMaker);
                }
            };

    public ElmyraService(
            Context context,
            ServiceConfigurationGoogle serviceConfig,
            UiEventLogger uiEventLogger) {
        mUiEventLogger = uiEventLogger;
        mLogger = new MetricsLogger();
        mPowerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        mWakeLock = mPowerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG);

        mActions = new ArrayList<>(serviceConfig.getActions());
        mActions.forEach(action -> action.setListener(mActionListener));
        mFeedbackEffects = new ArrayList<>(serviceConfig.getFeedbackEffects());
        mGates = new ArrayList<>(serviceConfig.getGates());
        mGates.forEach(gate -> gate.setListener(mGateListener));

        mGestureSensor = serviceConfig.getGestureSensor();
        if (mGestureSensor != null) {
            mGestureSensor.setGestureListener(mGestureListener);
        }
        updateSensorListener();
    }

    private void activateGates() {
        for (int i = 0; i < mGates.size(); i++) {
            mGates.get(i).activate();
        }
    }

    private void deactivateGates() {
        for (int i = 0; i < mGates.size(); i++) {
            mGates.get(i).deactivate();
        }
    }

    private Gate blockingGate() {
        for (int i = 0; i < mGates.size(); i++) {
            if (mGates.get(i).isBlocking()) {
                return mGates.get(i);
            }
        }
        return null;
    }

    private Action firstAvailableAction() {
        for (int i = 0; i < mActions.size(); i++) {
            if (mActions.get(i).isAvailable()) {
                return mActions.get(i);
            }
        }
        return null;
    }

    private void startListening() {
        if (mGestureSensor != null && !mGestureSensor.isListening()) {
            mGestureSensor.startListening();
        }
    }

    private void stopListening() {
        if (mGestureSensor == null || !mGestureSensor.isListening()) {
            return;
        }
        mGestureSensor.stopListening();
        for (int i = 0; i < mFeedbackEffects.size(); i++) {
            mFeedbackEffects.get(i).onRelease();
        }
        Action activeAction = updateActiveAction();
        if (activeAction != null) {
            activeAction.onProgress(0, GestureSensor.STAGE_NONE);
        }
    }

    private Action updateActiveAction() {
        Action activeAction = firstAvailableAction();
        if (mLastActiveAction != null && activeAction != mLastActiveAction) {
            Log.i(TAG, "Switching action from " + mLastActiveAction + " to " + activeAction);
            mLastActiveAction.onProgress(0, GestureSensor.STAGE_NONE);
        }
        mLastActiveAction = activeAction;
        return activeAction;
    }

    private void updateSensorListener() {
        Action activeAction = updateActiveAction();
        if (activeAction == null) {
            Log.i(TAG, "No available actions");
            deactivateGates();
            stopListening();
            return;
        }
        activateGates();
        Gate blockingGate = blockingGate();
        if (blockingGate != null) {
            Log.i(TAG, "Gated by " + blockingGate);
            stopListening();
            return;
        }
        Log.i(TAG, "Unblocked; current action: " + activeAction);
        startListening();
    }

    @Override
    public void dump(PrintWriter pw, String[] args) {
        pw.println("ElmyraService state:");
        pw.println("  Gates:");
        for (int i = 0; i < mGates.size(); i++) {
            pw.print("    ");
            if (mGates.get(i).isActive()) {
                pw.print(mGates.get(i).isBlocking() ? "X " : "O ");
            } else {
                pw.print("- ");
            }
            pw.println(mGates.get(i).toString());
        }
        pw.println("  Actions:");
        for (int i = 0; i < mActions.size(); i++) {
            pw.print("    ");
            pw.print(mActions.get(i).isAvailable() ? "O " : "X ");
            pw.println(mActions.get(i).toString());
        }
        pw.println("  Active: " + mLastActiveAction);
        pw.println("  Feedback Effects:");
        for (int i = 0; i < mFeedbackEffects.size(); i++) {
            pw.print("    ");
            pw.println(mFeedbackEffects.get(i).toString());
        }
        pw.println("  Gesture Sensor: " + mGestureSensor.toString());
        if (mGestureSensor instanceof Dumpable) {
            ((Dumpable) mGestureSensor).dump(pw, args);
        }
    }
}
