/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class Sample3C {
    private final Point3f mPoint;
    private final long mT;

    public Sample3C(float x, float y, float z, long t) {
        mPoint = new Point3f(x, y, z);
        mT = t;
    }

    public Point3f getPoint() {
        return mPoint;
    }

    public long getT() {
        return mT;
    }
}
