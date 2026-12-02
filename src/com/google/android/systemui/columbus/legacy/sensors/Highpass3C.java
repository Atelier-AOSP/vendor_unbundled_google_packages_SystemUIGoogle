/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

public class Highpass3C {
    private final Highpass1C mHighpassX = new Highpass1C();
    private final Highpass1C mHighpassY = new Highpass1C();
    private final Highpass1C mHighpassZ = new Highpass1C();

    public void init(Point3f point) {
        mHighpassX.init(point.x);
        mHighpassY.init(point.y);
        mHighpassZ.init(point.z);
    }

    public void setPara(float para) {
        mHighpassX.setPara(para);
        mHighpassY.setPara(para);
        mHighpassZ.setPara(para);
    }

    public Point3f update(Point3f point) {
        return new Point3f(
                mHighpassX.update(point.x), mHighpassY.update(point.y), mHighpassZ.update(point.z));
    }
}
