/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class Slope3C {
    private final Slope1C mSlopeX = new Slope1C();
    private final Slope1C mSlopeY = new Slope1C();
    private final Slope1C mSlopeZ = new Slope1C();

    public void init(Point3f point) {
        mSlopeX.init(point.x);
        mSlopeY.init(point.y);
        mSlopeZ.init(point.z);
    }

    public Point3f update(Point3f point, float scale) {
        return new Point3f(
                mSlopeX.update(point.x, scale),
                mSlopeY.update(point.y, scale),
                mSlopeZ.update(point.z, scale));
    }
}
