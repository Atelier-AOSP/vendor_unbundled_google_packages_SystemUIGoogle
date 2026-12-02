/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class Slope1C {
    private float mRawLastX;

    public void init(float x) {
        mRawLastX = x;
    }

    public float update(float x, float scale) {
        float scaled = x * scale;
        float delta = scaled - mRawLastX;
        mRawLastX = scaled;
        return delta;
    }
}
