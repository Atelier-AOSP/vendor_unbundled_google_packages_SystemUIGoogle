/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.setup

import com.android.internal.logging.UiEventLogger

enum class SetupUiEvent(private val id: Int) : UiEventLogger.UiEventEnum {
    SETUP_APPLY_SETTINGS_RESULT(2695);

    override fun getId() = id
}
