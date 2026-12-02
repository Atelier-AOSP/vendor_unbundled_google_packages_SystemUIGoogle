/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.actions

import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Backs [ActionCompat.state] for legacy actions, which only know whether they are available. */
class ActionCompatState {
    val state = MutableStateFlow<Action.State>(Action.State.Available())

    operator fun getValue(thisRef: Any?, property: KProperty<*>): StateFlow<Action.State> = state
}
