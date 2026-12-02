/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow

/** Holds the minmode state that [MinModeProvider] writes and [MinModeObserver] follows. */
@SysUISingleton
class MinModeStateDataSource @Inject constructor() {
    val minModeStateFlow = MutableStateFlow(MinModeState())

    suspend fun emitData(state: MinModeState) {
        minModeStateFlow.emit(state)
    }
}
