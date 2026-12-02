/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

import javax.inject.Inject;

/** Lockscreen gesture feedback. Every callback is empty in stock CP2A. */
public final class OpaLockscreen implements FeedbackEffect {
    @Inject
    public OpaLockscreen() {}

    @Override
    public void onProgress(float progress, int stage) {}

    @Override
    public void onRelease() {}

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {}
}
