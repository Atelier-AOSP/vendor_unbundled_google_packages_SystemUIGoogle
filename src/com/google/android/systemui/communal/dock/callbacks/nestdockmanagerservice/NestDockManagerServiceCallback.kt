/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.nestdockmanagerservice

import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.shared.condition.Monitor
import com.google.android.systemui.communal.dock.callbacks.nestdockmanagerservice.dagger.NestDockManagerComponent
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Keeps the Nest dock manager service connected while the dock conditions are met. Disconnects are
 * debounced so a short undock doesn't drop the connection.
 */
@OptIn(FlowPreview::class)
class NestDockManagerServiceCallback
@Inject
constructor(
    @Background bgScope: CoroutineScope,
    componentFactory: NestDockManagerComponent.Factory,
) : Monitor.Callback {

    private val connectionManager by lazy { componentFactory.create().connectionManager }

    private val conditionsMet = MutableStateFlow(false)

    init {
        conditionsMet
            .dropWhile { !it }
            .debounce { met -> if (met) 0.milliseconds else DEBOUNCE_DELAY }
            .distinctUntilChanged()
            .onEach { met ->
                if (met) {
                    connectionManager.start()
                } else {
                    connectionManager.stop()
                }
            }
            .launchIn(bgScope)
    }

    override fun onConditionsChanged(allConditionsMet: Boolean) {
        conditionsMet.value = allConditionsMet
    }

    private companion object {
        val DEBOUNCE_DELAY: Duration = 250.milliseconds
    }
}
