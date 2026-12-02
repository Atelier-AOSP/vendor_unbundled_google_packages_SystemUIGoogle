/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.os.Binder;
import android.os.SystemClock;
import android.util.TypedValue;

import com.android.systemui.Dumpable;

import com.google.android.systemui.elmyra.SnapshotConfiguration;
import com.google.android.systemui.elmyra.SnapshotController;
import com.google.android.systemui.elmyra.SnapshotLogger;
import com.google.android.systemui.elmyra.WestworldLogger;
import com.google.android.systemui.elmyra.proto.nano.ChassisProtos;
import com.google.android.systemui.elmyra.proto.nano.SnapshotProtos;
import com.google.android.systemui.elmyra.sensors.config.GestureConfiguration;
import com.google.android.systemui.res.R;
import com.google.protobuf.nano.MessageNano;

import java.io.PrintWriter;
import java.util.Base64;
import java.util.List;

/** Smooths raw sensor progress into gesture stages and keeps the gesture telemetry. */
public final class AssistGestureController implements Dumpable {
    private static final String OPA_ELMYRA_QUERY_SUBMITTED =
            "com.google.android.systemui.OPA_ELMYRA_QUERY_SUBMITTED";

    private final GestureSensor mGestureSensor;
    private final GestureConfiguration mGestureConfiguration;
    private final SnapshotLogger mCompleteGestures;
    private final SnapshotLogger mIncompleteGestures;
    private final SnapshotController mSnapshotController;
    private final WestworldLogger mWestworldLogger;
    private final float mProgressAlpha;
    private final float mProgressReportThreshold;
    private final long mGestureCooldownTime;
    private final long mFalsePrimeWindow;
    private GestureSensor.Listener mGestureListener;
    private ChassisProtos.Chassis mChassis;
    private float mGestureProgress;
    private boolean mIsFalsePrimed;
    private long mLastDetectionTime;

    private final class OPAQueryReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals(OPA_ELMYRA_QUERY_SUBMITTED)) {
                mCompleteGestures.didReceiveQuery();
                mWestworldLogger.didReceiveQuery();
            }
        }
    }

    public AssistGestureController(
            Context context,
            GestureSensor gestureSensor,
            GestureConfiguration gestureConfiguration,
            SnapshotConfiguration snapshotConfiguration) {
        IntentFilter filter = new IntentFilter();
        filter.addAction(OPA_ELMYRA_QUERY_SUBMITTED);
        context.registerReceiver(new OPAQueryReceiver(), filter, Context.RECEIVER_EXPORTED);

        mGestureSensor = gestureSensor;
        mGestureConfiguration = gestureConfiguration;

        Resources resources = context.getResources();
        TypedValue typedValue = new TypedValue();
        mCompleteGestures =
                new SnapshotLogger(
                        snapshotConfiguration != null
                                ? snapshotConfiguration.getCompleteGestures()
                                : 0);
        mIncompleteGestures =
                new SnapshotLogger(
                        snapshotConfiguration != null
                                ? snapshotConfiguration.getIncompleteGestures()
                                : 0);
        resources.getValue(R.dimen.elmyra_progress_alpha, typedValue, true);
        mProgressAlpha = typedValue.getFloat();
        resources.getValue(R.dimen.elmyra_progress_report_threshold, typedValue, true);
        mProgressReportThreshold = typedValue.getFloat();
        mGestureCooldownTime = resources.getInteger(R.integer.elmyra_gesture_cooldown_time);
        mFalsePrimeWindow =
                mGestureCooldownTime + resources.getInteger(R.integer.elmyra_false_prime_window);

        mSnapshotController =
                snapshotConfiguration != null
                        ? new SnapshotController(snapshotConfiguration)
                        : null;
        mWestworldLogger = new WestworldLogger(context, gestureConfiguration, mSnapshotController);
    }

    public void setGestureListener(GestureSensor.Listener listener) {
        mGestureListener = listener;
    }

    public void setSnapshotListener(SnapshotController.Listener listener) {
        if (mSnapshotController != null) {
            mSnapshotController.setListener(listener);
        }
    }

    public ChassisProtos.Chassis getChassisConfiguration() {
        return mChassis;
    }

    public void storeChassisConfiguration(ChassisProtos.Chassis chassis) {
        mChassis = chassis;
        mWestworldLogger.didReceiveChassis(chassis);
    }

    public void onGestureDetected(GestureSensor.DetectionProperties detectionProperties) {
        long now = SystemClock.uptimeMillis();
        if (now - mLastDetectionTime >= mGestureCooldownTime && !mIsFalsePrimed) {
            if (mGestureListener != null) {
                mGestureListener.onGestureDetected(detectionProperties);
            }
            if (mSnapshotController != null) {
                mSnapshotController.onGestureDetected(detectionProperties);
            }
            mWestworldLogger.onGestureDetected(detectionProperties);
            mLastDetectionTime = now;
        }
    }

    public void onGestureProgress(float progress) {
        if (progress == 0) {
            mGestureProgress = 0;
            mIsFalsePrimed = false;
        } else {
            mGestureProgress = mProgressAlpha * progress + (1 - mProgressAlpha) * mGestureProgress;
        }

        long timeSinceDetection = SystemClock.uptimeMillis() - mLastDetectionTime;
        if (timeSinceDetection < mGestureCooldownTime || mIsFalsePrimed) {
            return;
        }
        if (timeSinceDetection < mFalsePrimeWindow && progress == 1) {
            mIsFalsePrimed = true;
            return;
        }

        if (mGestureProgress < mProgressReportThreshold) {
            sendGestureProgress(0, GestureSensor.STAGE_NONE);
        } else {
            float reportedProgress =
                    (mGestureProgress - mProgressReportThreshold) / (1 - mProgressReportThreshold);
            sendGestureProgress(
                    reportedProgress,
                    progress == 1 ? GestureSensor.STAGE_PRIMED : GestureSensor.STAGE_PROGRESS);
        }
    }

    public void onSnapshotReceived(SnapshotProtos.Snapshot snapshot) {
        if (snapshot.header.gestureType == SnapshotProtos.SnapshotHeader.WESTWORLD) {
            mWestworldLogger.didReceiveSnapshot(snapshot);
        } else if (snapshot.header.gestureType == SnapshotProtos.SnapshotHeader.COMPLETE) {
            mCompleteGestures.addSnapshot(snapshot, System.currentTimeMillis());
        } else {
            mIncompleteGestures.addSnapshot(snapshot, System.currentTimeMillis());
        }
    }

    private void sendGestureProgress(float progress, int stage) {
        if (mGestureListener != null) {
            mGestureListener.onGestureProgress(progress, stage);
        }
        if (mSnapshotController != null) {
            mSnapshotController.onGestureProgress(progress, stage);
        }
        mWestworldLogger.onGestureProgress(progress, stage);
    }

    @Override
    public void dump(PrintWriter pw, String[] args) {
        if (mChassis != null) {
            for (int i = 0; i < mChassis.sensors.length; i++) {
                pw.print("sensors {");
                pw.print("  source: " + mChassis.sensors[i].source);
                pw.print("  gain: " + mChassis.sensors[i].gain);
                pw.print("  sensitivity: " + mChassis.sensors[i].sensitivity);
                pw.print("}");
            }
            pw.println();
        }

        boolean dumpGoogleServices = false;
        boolean dumpProto = false;
        for (String arg : args) {
            if (arg.equals("GoogleServices")) {
                dumpGoogleServices = true;
            } else if (arg.equals("proto")) {
                dumpProto = true;
            }
        }

        if (dumpGoogleServices && dumpProto) {
            dumpProto(pw);
        } else {
            mCompleteGestures.dump(pw, args);
            mIncompleteGestures.dump(pw, args);
        }
        pw.println("user_sensitivity: " + mGestureConfiguration.getSensitivity());
    }

    private void dumpProto(PrintWriter pw) {
        List<SnapshotLogger.Snapshot> incompleteSnapshots = mIncompleteGestures.getSnapshots();
        List<SnapshotLogger.Snapshot> completeSnapshots = mCompleteGestures.getSnapshots();
        int snapshotCount = completeSnapshots.size() + incompleteSnapshots.size();
        if (snapshotCount == 0) {
            return;
        }
        SnapshotProtos.Snapshots snapshots = new SnapshotProtos.Snapshots();
        snapshots.snapshots = new SnapshotProtos.Snapshot[snapshotCount];
        int i = 0;
        for (; i < incompleteSnapshots.size(); i++) {
            snapshots.snapshots[i] = incompleteSnapshots.get(i).getSnapshot();
        }
        for (int j = 0; j < completeSnapshots.size(); j++) {
            snapshots.snapshots[i + j] = completeSnapshots.get(j).getSnapshot();
        }
        byte[] output = MessageNano.toByteArray(snapshots);
        long token = Binder.clearCallingIdentity();
        pw.write(Base64.getEncoder().encodeToString(output));
        mCompleteGestures.getSnapshots().clear();
        mIncompleteGestures.getSnapshots().clear();
        Binder.restoreCallingIdentity(token);
    }
}
