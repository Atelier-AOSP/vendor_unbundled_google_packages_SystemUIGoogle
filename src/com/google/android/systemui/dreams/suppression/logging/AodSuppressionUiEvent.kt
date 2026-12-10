/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.logging

import com.android.internal.logging.UiEvent
import com.android.internal.logging.UiEventLogger

enum class AodSuppressionUiEvent(private val id: Int) : UiEventLogger.UiEventEnum {
    @UiEvent(doc = "Android Auto connected, not charging, thermal status none")
    AOD_SUPPRESSION_NOT_CHARGING_THERMAL_NONE(2958),
    @UiEvent(doc = "Android Auto connected, not charging, thermal status light")
    AOD_SUPPRESSION_NOT_CHARGING_THERMAL_LIGHT(2959),
    @UiEvent(doc = "Android Auto connected, not charging, thermal status moderate")
    AOD_SUPPRESSION_NOT_CHARGING_THERMAL_MODERATE(2960),
    @UiEvent(doc = "Android Auto connected, not charging, thermal status severe or higher")
    AOD_SUPPRESSION_NOT_CHARGING_THERMAL_SEVERE_OR_HIGHER(2961),
    @UiEvent(doc = "Android Auto connected, wired charging, thermal status none")
    AOD_SUPPRESSION_WIRED_THERMAL_NONE(2962),
    @UiEvent(doc = "Android Auto connected, wired charging, thermal status light")
    AOD_SUPPRESSION_WIRED_THERMAL_LIGHT(2963),
    @UiEvent(doc = "Android Auto connected, wired charging, thermal status moderate")
    AOD_SUPPRESSION_WIRED_THERMAL_MODERATE(2964),
    @UiEvent(doc = "Android Auto connected, wired charging, thermal status severe or higher")
    AOD_SUPPRESSION_WIRED_THERMAL_SEVERE_OR_HIGHER(2965),
    @UiEvent(doc = "Android Auto connected, wireless charging, thermal status none")
    AOD_SUPPRESSION_WIRELESS_THERMAL_NONE(2966),
    @UiEvent(doc = "Android Auto connected, wireless charging, thermal status light")
    AOD_SUPPRESSION_WIRELESS_THERMAL_LIGHT(2967),
    @UiEvent(doc = "Android Auto connected, wireless charging, thermal status moderate")
    AOD_SUPPRESSION_WIRELESS_THERMAL_MODERATE(2968),
    @UiEvent(doc = "Android Auto connected, wireless charging, thermal status severe or higher")
    AOD_SUPPRESSION_WIRELESS_THERMAL_SEVERE_OR_HIGHER(2969),
    @UiEvent(doc = "Ambient display suppressed while Android Auto is connected")
    AOD_SUPPRESSION_ACTION_SUPPRESSED(2974),
    @UiEvent(doc = "Ambient display suppression lifted") AOD_SUPPRESSION_ACTION_RESTORED(2975),
    @UiEvent(doc = "Android Auto connected") AOD_SUPPRESSION_METRICS_CONNECTED(2976),
    @UiEvent(doc = "Android Auto disconnected") AOD_SUPPRESSION_METRICS_DISCONNECTED(2977);

    override fun getId() = id
}
