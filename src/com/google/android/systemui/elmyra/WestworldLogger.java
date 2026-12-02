/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.app.StatsManager;
import android.content.Context;
import android.util.Log;
import android.util.StatsEvent;

import com.android.internal.util.ConcurrentUtils;
import com.android.systemui.shared.system.SysUiStatsLog;

import com.google.android.systemui.elmyra.proto.nano.ChassisProtos;
import com.google.android.systemui.elmyra.proto.nano.ElmyraAtoms;
import com.google.android.systemui.elmyra.proto.nano.SnapshotProtos;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.elmyra.sensors.config.GestureConfiguration;
import com.google.protobuf.nano.MessageNano;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Logs Elmyra gestures to statsd and serves the pulled snapshot atom. */
public final class WestworldLogger implements GestureSensor.Listener {
    private static final String TAG = "Elmyra/Logger";
    // Vendor pulled atom carrying ElmyraAtoms.ElmyraSnapshot; AOSP has no constant for it.
    private static final int ELMYRA_SNAPSHOT_ATOM = 150000; // ???
    private static final long SNAPSHOT_TIMEOUT_MS = 50;

    private final GestureConfiguration mGestureConfiguration;
    private final SnapshotController mSnapshotController;
    private final Object mMutex = new Object();
    private final StatsManager.StatsPullAtomCallback mWestworldCallback = this::onPullAtom;
    private ChassisProtos.Chassis mChassis = null;
    private SnapshotProtos.Snapshot mSnapshot = null;
    private CountDownLatch mCountDownLatch;

    public WestworldLogger(
            Context context,
            GestureConfiguration gestureConfiguration,
            SnapshotController snapshotController) {
        mGestureConfiguration = gestureConfiguration;
        mSnapshotController = snapshotController;
        registerWithStatsManager(context);
    }

    private void registerWithStatsManager(Context context) {
        StatsManager statsManager = (StatsManager) context.getSystemService(Context.STATS_MANAGER);
        if (statsManager == null) {
            Log.d(TAG, "Failed to get StatsManager");
        }
        try {
            statsManager.setPullAtomCallback(
                    ELMYRA_SNAPSHOT_ATOM,
                    null /* metadata */,
                    ConcurrentUtils.DIRECT_EXECUTOR,
                    mWestworldCallback);
        } catch (RuntimeException e) {
            // Also reached when there is no StatsManager.
            Log.d(TAG, "Failed to register callback with StatsManager");
            e.printStackTrace();
        }
    }

    private int onPullAtom(int atomTag, List<StatsEvent> data) {
        Log.d(TAG, "Receiving pull request from statsd.");
        if (mSnapshotController == null) {
            Log.d(TAG, "Snapshot Controller is null, returning.");
            return StatsManager.PULL_SKIP;
        }
        synchronized (mMutex) {
            if (mCountDownLatch != null) {
                return StatsManager.PULL_SKIP;
            }
            mCountDownLatch = new CountDownLatch(1);
        }
        mSnapshotController.onWestworldPull();
        try {
            long startTime = System.currentTimeMillis();
            mCountDownLatch.await(SNAPSHOT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            Log.d(
                    TAG,
                    "Snapshot took "
                            + Long.toString(System.currentTimeMillis() - startTime)
                            + " milliseconds.");
            synchronized (mMutex) {
                if (mSnapshot == null || mChassis == null) {
                    mCountDownLatch = null;
                    return StatsManager.PULL_SKIP;
                }
                ElmyraAtoms.ElmyraSnapshot elmyraSnapshot = new ElmyraAtoms.ElmyraSnapshot();
                mSnapshot.sensitivitySetting = mGestureConfiguration.getSensitivity();
                elmyraSnapshot.snapshot = mSnapshot;
                elmyraSnapshot.chassis = mChassis;
                data.add(
                        StatsEvent.newBuilder()
                                .setAtomId(atomTag)
                                .writeByteArray(MessageNano.toByteArray(elmyraSnapshot.snapshot))
                                .writeByteArray(MessageNano.toByteArray(elmyraSnapshot.chassis))
                                .build());
                mSnapshot = null;
            }
        } catch (IllegalMonitorStateException e) {
            Log.d(TAG, e.getMessage());
        } catch (InterruptedException e) {
            Log.d(TAG, e.getMessage());
        }
        synchronized (mMutex) {
            mCountDownLatch = null;
            mSnapshot = null;
        }
        return StatsManager.PULL_SUCCESS;
    }

    public void didReceiveChassis(ChassisProtos.Chassis chassis) {
        mChassis = chassis;
    }

    public void didReceiveSnapshot(SnapshotProtos.Snapshot snapshot) {
        synchronized (mMutex) {
            mSnapshot = snapshot;
            if (mCountDownLatch != null) {
                mCountDownLatch.countDown();
            }
        }
    }

    public void didReceiveQuery() {
        SysUiStatsLog.write(
                SysUiStatsLog.ASSIST_GESTURE_FEEDBACK_REPORTED,
                SysUiStatsLog
                        .ASSIST_GESTURE_FEEDBACK_REPORTED__FEEDBACK_TYPE__ASSIST_GESTURE_FEEDBACK_USED);
    }

    @Override
    public void onGestureDetected(GestureSensor.DetectionProperties detectionProperties) {
        SysUiStatsLog.write(
                SysUiStatsLog.ASSIST_GESTURE_STAGE_REPORTED,
                SysUiStatsLog
                        .ASSIST_GESTURE_STAGE_REPORTED__GESTURE_STAGE__ASSIST_GESTURE_STAGE_DETECTED);
    }

    @Override
    public void onGestureProgress(float progress, int stage) {
        SysUiStatsLog.write(SysUiStatsLog.ASSIST_GESTURE_PROGRESS_REPORTED, (int) (progress * 100));
        SysUiStatsLog.write(SysUiStatsLog.ASSIST_GESTURE_STAGE_REPORTED, stage);
    }
}
