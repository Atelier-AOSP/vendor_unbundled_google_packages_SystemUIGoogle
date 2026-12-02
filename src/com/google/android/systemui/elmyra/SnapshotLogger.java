/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.os.Binder;

import com.android.systemui.Dumpable;

import com.google.android.systemui.elmyra.proto.nano.ChassisProtos;
import com.google.android.systemui.elmyra.proto.nano.SnapshotProtos;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/** Ring buffer of the most recent gesture snapshots. */
public final class SnapshotLogger implements Dumpable {
    private final int mSnapshotCapacity;
    private final List<Snapshot> mSnapshots;

    /** A snapshot and the wall time it was received. */
    public static final class Snapshot {
        private final SnapshotProtos.Snapshot mSnapshot;
        private final long mTimestamp;

        Snapshot(SnapshotProtos.Snapshot snapshot, long timestamp) {
            mSnapshot = snapshot;
            mTimestamp = timestamp;
        }

        public SnapshotProtos.Snapshot getSnapshot() {
            return mSnapshot;
        }

        public long getTimestamp() {
            return mTimestamp;
        }
    }

    public SnapshotLogger(int capacity) {
        mSnapshotCapacity = capacity;
        mSnapshots = new ArrayList<>(capacity);
    }

    public void addSnapshot(SnapshotProtos.Snapshot snapshot, long timestamp) {
        if (mSnapshots.size() == mSnapshotCapacity) {
            mSnapshots.remove(0);
        }
        mSnapshots.add(new Snapshot(snapshot, timestamp));
    }

    public List<Snapshot> getSnapshots() {
        return mSnapshots;
    }

    public void didReceiveQuery() {
        if (mSnapshots.size() > 0) {
            mSnapshots.get(mSnapshots.size() - 1).getSnapshot().header.feedback =
                    SnapshotProtos.SnapshotHeader.POSITIVE;
        }
    }

    @Override
    public void dump(PrintWriter pw, String[] args) {
        long token = Binder.clearCallingIdentity();
        try {
            dumpInternal(pw);
        } finally {
            Binder.restoreCallingIdentity(token);
        }
    }

    private void dumpInternal(PrintWriter pw) {
        pw.println("Dumping Elmyra Snapshots");
        for (int i = 0; i < mSnapshots.size(); i++) {
            SnapshotProtos.Snapshot snapshot = mSnapshots.get(i).getSnapshot();
            pw.println("SystemTime: " + mSnapshots.get(i).getTimestamp());
            pw.println("Snapshot: " + i);
            pw.print("header {");
            pw.print("  identifier: " + snapshot.header.identifier);
            pw.print("  gesture_type: " + snapshot.header.gestureType);
            pw.print("  feedback: " + snapshot.header.feedback);
            pw.print("}");
            for (int j = 0; j < snapshot.events.length; j++) {
                pw.print("events {");
                SnapshotProtos.Event event = snapshot.events[j];
                if (event.hasGestureStage()) {
                    pw.print("  gesture_stage: " + event.getGestureStage());
                } else if (event.hasSensorEvent()) {
                    ChassisProtos.SensorEvent sensorEvent = event.getSensorEvent();
                    pw.print("  sensor_event {");
                    pw.print("    timestamp: " + sensorEvent.timestamp);
                    for (int k = 0; k < sensorEvent.values.length; k++) {
                        pw.print("    values: " + sensorEvent.values[k]);
                    }
                    pw.print("  }");
                }
                pw.print("}");
            }
            pw.println("sensitivity_setting: " + snapshot.sensitivitySetting);
            pw.println();
        }
        mSnapshots.clear();
        pw.println("Finished Dumping Elmyra Snapshots");
    }
}
