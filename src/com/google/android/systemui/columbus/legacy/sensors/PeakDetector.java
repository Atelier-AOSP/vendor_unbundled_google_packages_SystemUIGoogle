/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class PeakDetector {
    private static final long MAX_TAP_DURATION_NS = 120_000_000L;

    private float mMinNoiseTolerate = 0f;
    private int mWindowSize = 0;
    private int mPeakId = -1;
    private float mAmplitude = 0f;
    private float mNoiseTolerate;
    private long mTimestamp = 0;
    private float mAmplitudeReference = 0f;

    public void setMinNoiseTolerate(float minNoiseTolerate) {
        mMinNoiseTolerate = minNoiseTolerate;
    }

    public void setWindowSize(int windowSize) {
        mWindowSize = windowSize;
    }

    public int getPeakId() {
        return mPeakId;
    }

    public float getAmplitude() {
        return mAmplitude;
    }

    public void update(float value, long t) {
        mPeakId--;
        if (mPeakId < 0) {
            mAmplitude = 0f;
            mAmplitudeReference = 0f;
            mTimestamp = 0;
            mPeakId = 0;
        }
        mNoiseTolerate = mMinNoiseTolerate;
        float noiseTolerate = Math.max(mAmplitude, value) / 5f;
        if (noiseTolerate > mNoiseTolerate) {
            mNoiseTolerate = noiseTolerate;
        }
        float drop = mAmplitudeReference - value;
        if (drop < 0f) {
            mAmplitudeReference = value;
            if ((mTimestamp == 0 || (t - mTimestamp < MAX_TAP_DURATION_NS && mAmplitude < value))
                    && value >= mNoiseTolerate) {
                mPeakId = mWindowSize - 1;
                mAmplitude = value;
                mTimestamp = t;
            }
        } else if (drop > mNoiseTolerate) {
            mAmplitudeReference = value;
        }
    }
}
