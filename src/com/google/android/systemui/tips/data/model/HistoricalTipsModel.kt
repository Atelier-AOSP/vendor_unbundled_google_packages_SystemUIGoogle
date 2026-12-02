/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.tips.data.model

/** When a tip was last sent, when it was sent before that, and how often it was sent. */
data class HistoricalTipsModel(
    val lastTimestamp: Long,
    val penultimateTimestamp: Long,
    val count: Int,
)
