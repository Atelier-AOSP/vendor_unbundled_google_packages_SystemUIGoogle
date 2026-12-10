/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.util

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class FlowListener<T>(
    private val scope: CoroutineScope,
    private val context: CoroutineContext,
    private val onChange: (T) -> Unit,
) {
    private val activeJobs = mutableMapOf<Flow<T>, Job>()

    fun startListeningTo(flow: Flow<T>) {
        activeJobs.computeIfAbsent(flow) { scope.launch(context) { flow.collect(onChange) } }
    }

    fun stopListening() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }
}
