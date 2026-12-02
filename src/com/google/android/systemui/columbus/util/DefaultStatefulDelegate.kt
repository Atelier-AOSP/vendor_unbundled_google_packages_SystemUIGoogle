/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DefaultStatefulDelegate<T>(initialState: T) : Stateful<T> {
    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<T> = _state.asStateFlow()
    val subscriptionCount: StateFlow<Int> = _state.subscriptionCount

    fun setState(state: T) {
        _state.value = state
    }
}
