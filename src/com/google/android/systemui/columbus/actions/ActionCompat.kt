/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.actions

import com.google.android.systemui.columbus.legacy.sensors.GestureSensor
import com.google.android.systemui.columbus.util.Listenable
import com.google.android.systemui.columbus.util.Stateful

/** Surface of a Quick Tap action that ColumbusService and the legacy gates work with. */
interface ActionCompat : Stateful<Action.State>, Listenable {
    // Stock devirtualized this to the legacy Action, its only implementation.
    val isAvailable: Boolean

    fun onGestureDetected(flags: Int, detectionProperties: GestureSensor.DetectionProperties?)

    fun updateFeedbackEffects(flags: Int, detectionProperties: GestureSensor.DetectionProperties?)
}
