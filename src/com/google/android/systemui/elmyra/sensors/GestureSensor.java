/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors;

import com.android.systemui.shared.system.SysUiStatsLog;

import java.util.Random;

/** Source of squeeze gestures. */
public interface GestureSensor {
    // Gesture stages passed to Listener#onGestureProgress. WestworldLogger logs them unchanged as
    // AssistGestureStageEnum values.
    int STAGE_NONE =
            SysUiStatsLog
                    .ASSIST_GESTURE_STAGE_REPORTED__GESTURE_STAGE__ASSIST_GESTURE_STAGE_UNKNOWN;
    int STAGE_PROGRESS =
            SysUiStatsLog
                    .ASSIST_GESTURE_STAGE_REPORTED__GESTURE_STAGE__ASSIST_GESTURE_STAGE_PROGRESS;
    int STAGE_PRIMED =
            SysUiStatsLog.ASSIST_GESTURE_STAGE_REPORTED__GESTURE_STAGE__ASSIST_GESTURE_STAGE_PRIMED;

    boolean isListening();

    void setGestureListener(Listener listener);

    void startListening();

    void stopListening();

    /** Details of a detected gesture. */
    final class DetectionProperties {
        private final boolean mHapticConsumed;
        private final boolean mHostSuspended;
        private final long mActionId;

        public DetectionProperties(boolean hapticConsumed, boolean hostSuspended) {
            mHapticConsumed = hapticConsumed;
            mHostSuspended = hostSuspended;
            mActionId = new Random().nextLong();
        }

        public boolean isHapticConsumed() {
            return mHapticConsumed;
        }

        public boolean isHostSuspended() {
            return mHostSuspended;
        }

        public long getActionId() {
            return mActionId;
        }
    }

    /** Receives gesture progress and detections. */
    interface Listener {
        void onGestureDetected(DetectionProperties detectionProperties);

        void onGestureProgress(float progress, int stage);
    }
}
