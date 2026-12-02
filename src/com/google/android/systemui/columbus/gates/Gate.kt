/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.google.android.systemui.columbus.util.Describable

interface Gate : Describable, GateCompat {
    sealed interface State : Describable {
        data class Open(val reason: String? = null) : State {
            override val description: String
                get() = "Open" + (reason?.let { "; $it" } ?: "")
        }

        data class Closed(val reason: String) : State {
            override val description = "Closed; $reason"
        }
    }
}
