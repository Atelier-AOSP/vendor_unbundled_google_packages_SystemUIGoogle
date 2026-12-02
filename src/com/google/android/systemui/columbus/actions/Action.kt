/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.actions

import com.google.android.systemui.columbus.util.Describable

// ??? Only the State classes survive R8 in stock; the rest of the flow based Action interface
// is unused there and could not be recovered.
interface Action {
    sealed interface State : Describable {
        data class Available(val reason: String? = null) : State {
            // ??? R8 removed the stock description getter; this mirrors Gate.State.Open.
            override val description: String
                get() = "Available" + (reason?.let { "; $it" } ?: "")
        }

        data class Unavailable(val reason: String? = null) : State {
            // ??? R8 removed the stock description getter; this mirrors Gate.State.Open.
            override val description: String
                get() = "Unavailable" + (reason?.let { "; $it" } ?: "")
        }
    }
}
