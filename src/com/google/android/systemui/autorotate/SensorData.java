/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.autorotate;

/** One sample of the device orientation debug sensor. */
class SensorData {
    final float mValueX;
    final float mValueY;
    final float mValueZ;
    final int mSensorIdentifier;
    final long mTimestampMillis;

    SensorData(
            float valueX, float valueY, float valueZ, int sensorIdentifier, long timestampMillis) {
        mValueX = valueX;
        mValueY = valueY;
        mValueZ = valueZ;
        mSensorIdentifier = sensorIdentifier;
        mTimestampMillis = timestampMillis;
    }
}
