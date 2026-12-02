/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Launches every [CoroutineInitializer] in a main-thread scope. */
@SysUISingleton
class CoroutineScopeCoreStartable
@Inject
constructor(private val initializers: Set<@JvmSuppressWildcards CoroutineInitializer>) :
    CoreStartable {
    private val scope = MainScope()
    private var job: Job? = null

    override fun start() {
        check(job == null) { "Already started" }
        job = scope.launch { initializers.forEach { launch { it.initialize() } } }
    }
}
