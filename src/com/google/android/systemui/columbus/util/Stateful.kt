/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.util

import kotlinx.coroutines.flow.StateFlow

interface Stateful<T> {
    val state: StateFlow<T>
}
