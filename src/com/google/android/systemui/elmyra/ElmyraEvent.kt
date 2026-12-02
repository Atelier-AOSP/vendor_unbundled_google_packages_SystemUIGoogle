/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra

import com.android.internal.logging.UiEvent
import com.android.internal.logging.UiEventLogger

enum class ElmyraEvent(private val id: Int) : UiEventLogger.UiEventEnum {
    @UiEvent(doc = "Active Edge gesture primed") ELMYRA_PRIMED(559),
    @UiEvent(doc = "Active Edge gesture released without triggering") ELMYRA_RELEASED(560),
    @UiEvent(doc = "Active Edge triggered while the application processor was suspended")
    ELMYRA_TRIGGERED_AP_SUSPENDED(561),
    @UiEvent(doc = "Active Edge triggered with the screen off") ELMYRA_TRIGGERED_SCREEN_OFF(575),
    @UiEvent(doc = "Active Edge triggered with the screen on") ELMYRA_TRIGGERED_SCREEN_ON(576);

    override fun getId() = id
}
