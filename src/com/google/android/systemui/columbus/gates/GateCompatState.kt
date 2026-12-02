/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Backs [GateCompat.state] for legacy gates, which only know whether they are blocking. */
class GateCompatState {
    val state = MutableStateFlow<Gate.State>(Gate.State.Open())

    operator fun getValue(thisRef: Any?, property: KProperty<*>): StateFlow<Gate.State> = state
}
