/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.google.android.systemui.columbus.util.Listenable
import com.google.android.systemui.columbus.util.Stateful

/** Common surface of the flow based gates and the legacy ones, so either can be injected. */
interface GateCompat : Stateful<Gate.State>, Listenable {
    fun isActive(): Boolean

    fun isBlocking(): Boolean
}
