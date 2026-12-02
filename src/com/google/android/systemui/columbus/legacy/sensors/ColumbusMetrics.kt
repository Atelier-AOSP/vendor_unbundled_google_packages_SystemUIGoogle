/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors

import android.frameworks.stats.IStats
import android.util.Log

object ColumbusMetrics {
    const val TAG = "Columbus/Metrics"
    val ISTATS_INSTANCE_NAME = "${IStats.DESCRIPTOR}/default"
    val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
}
