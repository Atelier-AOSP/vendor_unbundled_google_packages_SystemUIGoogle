/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.columbus.legacy.ColumbusSettings
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SysUISingleton
class QuickTapDisabled
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @Background private val bgContext: CoroutineContext,
    columbusSettings: ColumbusSettings,
) : Gate by delegate {
    private val mutex = Mutex()
    private val enabledFlow = conflatedCallbackFlow {
        val listener =
            object : ColumbusSettings.ColumbusSettingsChangeListener {
                override fun onColumbusEnabledChange(enabled: Boolean) {
                    trySend(enabled)
                }
            }
        columbusSettings.registerColumbusSettingsChangeListener(listener)
        send(withContext(bgContext) { columbusSettings.isColumbusEnabled() })
        awaitClose { columbusSettings.unregisterColumbusSettingsChangeListener(listener) }
    }
    private var collectEnabledJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectEnabledJob == null) {
                    collectEnabledJob =
                        delegate.scope.launch(mainContext) {
                            enabledFlow.collect { enabled ->
                                delegate.setState(
                                    if (enabled) Gate.State.Open()
                                    else Gate.State.Closed("Quick Tap disabled")
                                )
                            }
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectEnabledJob?.cancel()
                collectEnabledJob = null
            }
        }
    }

    override fun toString(): String = delegate.description
}
