/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class Highpass1C {
    private float mPara = 1f;
    private float mLastX = 0f;
    private float mLastY = 0f;

    public void init(float x) {
        mLastX = x;
        mLastY = x;
    }

    public void setPara(float para) {
        mPara = para;
    }

    public float update(float x) {
        if (mPara == 1f) {
            return x;
        }
        float y = (x - mLastX) * mPara + mLastY * mPara;
        mLastY = y;
        mLastX = x;
        return y;
    }
}
