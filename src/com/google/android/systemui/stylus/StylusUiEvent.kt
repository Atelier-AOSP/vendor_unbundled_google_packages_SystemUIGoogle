/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import com.android.internal.logging.UiEventLogger

// The @UiEvent docs are not recoverable from the bytecode.
enum class StylusUiEvent(private val _id: Int) : UiEventLogger.UiEventEnum {
    STYLUS_OOBE_STARTED_BLUETOOTH_DISABLED(1463);

    override fun getId() = _id
}
