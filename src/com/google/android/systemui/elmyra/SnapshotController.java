/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;

import com.google.android.systemui.elmyra.proto.nano.SnapshotProtos;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.Random;

/** Requests sensor snapshots from the gesture sensor around gestures. */
public final class SnapshotController implements GestureSensor.Listener {
    private static final int MSG_REQUEST_SNAPSHOT = 1;

    private final int mSnapshotDelayAfterGesture;
    private int mLastGestureStage = GestureSensor.STAGE_NONE;
    private Listener mSnapshotListener;

    private final Handler mHandler =
            new Handler(Looper.getMainLooper()) {
                @Override
                public void handleMessage(Message msg) {
                    if (msg.what == MSG_REQUEST_SNAPSHOT) {
                        requestSnapshot((SnapshotProtos.SnapshotHeader) msg.obj);
                    }
                }
            };

    /** Sends snapshot requests to the sensor. */
    public interface Listener {
        void onSnapshotRequested(SnapshotProtos.SnapshotHeader header);
    }

    public SnapshotController(SnapshotConfiguration snapshotConfiguration) {
        mSnapshotDelayAfterGesture = snapshotConfiguration.getSnapshotDelay();
    }

    public void setListener(Listener listener) {
        mSnapshotListener = listener;
    }

    @Override
    public void onGestureDetected(GestureSensor.DetectionProperties detectionProperties) {
        SnapshotProtos.SnapshotHeader header = new SnapshotProtos.SnapshotHeader();
        header.gestureType = SnapshotProtos.SnapshotHeader.COMPLETE;
        header.identifier = detectionProperties != null ? detectionProperties.getActionId() : 0;
        mLastGestureStage = GestureSensor.STAGE_NONE;
        mHandler.sendMessageDelayed(
                mHandler.obtainMessage(MSG_REQUEST_SNAPSHOT, header), mSnapshotDelayAfterGesture);
    }

    @Override
    public void onGestureProgress(float progress, int stage) {
        if (mLastGestureStage == GestureSensor.STAGE_PRIMED
                && stage != GestureSensor.STAGE_PRIMED) {
            SnapshotProtos.SnapshotHeader header = new SnapshotProtos.SnapshotHeader();
            header.identifier = new Random().nextLong();
            header.gestureType = SnapshotProtos.SnapshotHeader.INCOMPLETE;
            requestSnapshot(header);
        }
        mLastGestureStage = stage;
    }

    /** Requests a snapshot for a statsd pull. */
    public void onWestworldPull() {
        SnapshotProtos.SnapshotHeader header = new SnapshotProtos.SnapshotHeader();
        header.gestureType = SnapshotProtos.SnapshotHeader.WESTWORLD;
        header.identifier = 0;
        mHandler.sendMessage(mHandler.obtainMessage(MSG_REQUEST_SNAPSHOT, header));
    }

    private void requestSnapshot(SnapshotProtos.SnapshotHeader header) {
        if (mSnapshotListener != null) {
            mSnapshotListener.onSnapshotRequested(header);
        }
    }
}
