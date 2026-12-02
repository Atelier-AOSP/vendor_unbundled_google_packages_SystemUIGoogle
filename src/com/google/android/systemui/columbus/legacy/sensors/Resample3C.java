/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

/** Linearly resamples a 3-axis signal to a fixed interval. */
public class Resample3C {
    private long mInterval = 0;
    private long mRawLastT;
    private float mRawLastX;
    private float mRawLastY;
    private float mRawLastZ;
    private long mResampledLastT;
    private float mResampledThisX = 0f;
    private float mResampledThisY;
    private float mResampledThisZ;

    public void init(float x, float y, float z, long t, long interval) {
        mRawLastX = x;
        mRawLastY = y;
        mRawLastZ = z;
        mRawLastT = t;
        mResampledThisX = x;
        mResampledThisY = y;
        mResampledThisZ = z;
        mResampledLastT = t;
        mInterval = interval;
    }

    public long getInterval() {
        return mInterval;
    }

    public void setResampledLastT(long t) {
        mResampledLastT = t;
    }

    public Sample3C getResults() {
        return new Sample3C(mResampledThisX, mResampledThisY, mResampledThisZ, mResampledLastT);
    }

    public boolean update(float x, float y, float z, long t) {
        if (t == mRawLastT) {
            return false;
        }
        long interval = mInterval > 0 ? mInterval : t - mRawLastT;
        long nextT = mResampledLastT + interval;
        if (t < nextT) {
            setRawLast(x, y, z, t);
            return false;
        }
        float ratio = (float) (nextT - mRawLastT) / (t - mRawLastT);
        mResampledThisX = (x - mRawLastX) * ratio + mRawLastX;
        mResampledThisY = (y - mRawLastY) * ratio + mRawLastY;
        mResampledThisZ = (z - mRawLastZ) * ratio + mRawLastZ;
        mResampledLastT = nextT;
        if (mRawLastT < nextT) {
            setRawLast(x, y, z, t);
        }
        return true;
    }

    private void setRawLast(float x, float y, float z, long t) {
        mRawLastT = t;
        mRawLastX = x;
        mRawLastY = y;
        mRawLastZ = z;
    }
}
