/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.autorotate;

import android.app.StatsManager;
import android.hardware.Sensor;
import android.os.SystemClock;
import android.util.Log;
import android.util.Pair;
import android.util.StatsEvent;

import com.android.internal.util.ConcurrentUtils;
import com.android.internal.util.FrameworkStatsLog;

import com.google.android.systemui.autorotate.proto.nano.AutorotateProto;
import com.google.protobuf.nano.MessageNano;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

import javax.inject.Inject;

/** Logs device rotations and serves the sensor data around them to statsd. */
public class DataLogger {
    private static final String TAG = "Autorotate-DataLogger";

    // Snapshots older than this were not pulled for the rotation they belong to.
    private static final long MAX_PULL_DELAY_NANOS = 5_000_000_000L;

    private final StatsManager mStatsManager;
    private final Queue<Pair<SensorData[], Integer>> mDataQueue = new LinkedList<>();
    private long mLastPullTimeNanos = 0;

    @Inject
    public DataLogger(StatsManager statsManager) {
        mStatsManager = statsManager;
    }

    void setStatsPullAtomCallback() {
        if (mStatsManager == null) {
            return;
        }
        mStatsManager.setPullAtomCallback(
                FrameworkStatsLog.DEVICE_ROTATED_DATA,
                null,
                ConcurrentUtils.DIRECT_EXECUTOR,
                new StatsPullAtomCallbackImpl());
        Log.d(TAG, "Registered to statsd for pull");
    }

    void unregisterPullAtomCallback() {
        if (mStatsManager == null) {
            return;
        }
        mStatsManager.clearPullAtomCallback(FrameworkStatsLog.DEVICE_ROTATED_DATA);
    }

    void queueDataIfNeeded(SensorData[] sensorData, int rotation) {
        if (sensorData == null || sensorData.length == 0 || sensorData[0] == null) {
            return;
        }
        if (SystemClock.elapsedRealtimeNanos() - mLastPullTimeNanos > MAX_PULL_DELAY_NANOS) {
            mDataQueue.clear();
        }
        mDataQueue.add(Pair.create(sensorData, rotation));
    }

    void clearDataQueue() {
        mDataQueue.clear();
    }

    void logRotationPreindication(long timestampMillis, int rotation) {
        FrameworkStatsLog.write(
                FrameworkStatsLog.DEVICE_ROTATED,
                timestampMillis,
                rotationToDeviceRotatedOrientation(rotation),
                FrameworkStatsLog.DEVICE_ROTATED__ROTATION_EVENT_TYPE__PREINDICATION);
    }

    void logRotationDataReady(long timestampMillis, int rotation) {
        FrameworkStatsLog.write(
                FrameworkStatsLog.DEVICE_ROTATED,
                timestampMillis,
                rotationToDeviceRotatedOrientation(rotation),
                FrameworkStatsLog.DEVICE_ROTATED__ROTATION_EVENT_TYPE__DATA_READY);
    }

    private int pullAtomData(List<StatsEvent> data) {
        Log.d(TAG, "Received pull request from statsd.");
        mLastPullTimeNanos = SystemClock.elapsedRealtimeNanos();
        Pair<SensorData[], Integer> snapshot = mDataQueue.poll();
        SensorData[] sensorData = snapshot.first;
        int rotation = snapshot.second;
        if (sensorData == null || sensorData.length == 0 || sensorData[0] == null) {
            return StatsManager.PULL_SUCCESS;
        }

        AutorotateProto.DeviceRotatedSensorData proto =
                new AutorotateProto.DeviceRotatedSensorData();
        AutorotateProto.DeviceRotatedSensorHeader header =
                new AutorotateProto.DeviceRotatedSensorHeader();
        header.timestampBase = sensorData[0].mTimestampMillis;
        proto.header = header;
        AutorotateProto.DeviceRotatedSensorSample[] samples =
                new AutorotateProto.DeviceRotatedSensorSample[sensorData.length];
        for (int i = 0; i < sensorData.length; i++) {
            AutorotateProto.DeviceRotatedSensorSample sample =
                    new AutorotateProto.DeviceRotatedSensorSample();
            SensorData datum = sensorData[i];
            sample.timestampOffset = (int) (datum.mTimestampMillis - header.timestampBase);
            sample.sensorType =
                    datum.mSensorIdentifier == Sensor.TYPE_GYROSCOPE
                            ? AutorotateProto.DeviceRotatedSensorSample.GYRO
                            : datum.mSensorIdentifier;
            sample.xValue = datum.mValueX;
            sample.yValue = datum.mValueY;
            sample.zValue = datum.mValueZ;
            samples[i] = sample;
        }
        proto.sample = samples;
        data.add(
                FrameworkStatsLog.buildStatsEvent(
                        FrameworkStatsLog.DEVICE_ROTATED_DATA,
                        MessageNano.toByteArray(proto),
                        rotationToDeviceRotatedDataOrientation(rotation)));
        return StatsManager.PULL_SUCCESS;
    }

    private static int rotationToDeviceRotatedOrientation(int rotation) {
        switch (rotation) {
            case 0:
                return FrameworkStatsLog.DEVICE_ROTATED__PROPOSED_ORIENTATION__ROTATION_0;
            case 1:
                return FrameworkStatsLog.DEVICE_ROTATED__PROPOSED_ORIENTATION__ROTATION_90;
            case 2:
                return FrameworkStatsLog.DEVICE_ROTATED__PROPOSED_ORIENTATION__ROTATION_180;
            case 3:
                return FrameworkStatsLog.DEVICE_ROTATED__PROPOSED_ORIENTATION__ROTATION_270;
            default:
                return FrameworkStatsLog.DEVICE_ROTATED__PROPOSED_ORIENTATION__UNKNOWN;
        }
    }

    private static int rotationToDeviceRotatedDataOrientation(int rotation) {
        switch (rotation) {
            case 0:
                return FrameworkStatsLog.DEVICE_ROTATED_DATA__PROPOSED_ORIENTATION__ROTATION_0;
            case 1:
                return FrameworkStatsLog.DEVICE_ROTATED_DATA__PROPOSED_ORIENTATION__ROTATION_90;
            case 2:
                return FrameworkStatsLog.DEVICE_ROTATED_DATA__PROPOSED_ORIENTATION__ROTATION_180;
            case 3:
                return FrameworkStatsLog.DEVICE_ROTATED_DATA__PROPOSED_ORIENTATION__ROTATION_270;
            default:
                return FrameworkStatsLog.DEVICE_ROTATED_DATA__PROPOSED_ORIENTATION__UNKNOWN;
        }
    }

    private class StatsPullAtomCallbackImpl implements StatsManager.StatsPullAtomCallback {
        @Override
        public int onPullAtom(int atomTag, List<StatsEvent> data) {
            if (atomTag != FrameworkStatsLog.DEVICE_ROTATED_DATA) {
                throw new UnsupportedOperationException("Unknown tagId: " + atomTag);
            }
            return pullAtomData(data);
        }
    }
}
