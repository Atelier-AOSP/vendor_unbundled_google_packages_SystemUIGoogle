/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import com.google.android.systemui.elmyra.sensors.GestureSensor;

/** Visual or haptic response to the gesture. */
public interface FeedbackEffect {
    void onProgress(float progress, int stage);

    void onRelease();

    void onResolve(GestureSensor.DetectionProperties detectionProperties);
}
