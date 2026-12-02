/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.domain

import com.android.internal.util.LatencyTracker

class LatencyTrackerWrapper(private val tracker: LatencyTracker?, private val cuj: Int) {
    fun onActionStart() {
        tracker?.onActionStart(cuj)
    }

    fun onActionEnd() {
        tracker?.onActionEnd(cuj)
    }

    fun onActionCancel() {
        tracker?.onActionCancel(cuj)
    }
}
