/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.model

data class AodSuppressionSettings(
    val isAodSuppressionEnabled: Boolean,
    val isThermalConditionEnabled: Boolean,
    val isMetricsLoggingEnabled: Boolean,
)
