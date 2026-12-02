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
class SilenceAlertsDisabled
@Inject
constructor(
    private val delegate: DefaultGateDelegate,
    @Main private val mainContext: CoroutineContext,
    @Background private val bgContext: CoroutineContext,
    private val columbusSettings: ColumbusSettings,
) : Gate by delegate {
    private val mutex = Mutex()
    private val silenceAlertsEnabled = conflatedCallbackFlow {
        val listener =
            object : ColumbusSettings.ColumbusSettingsChangeListener {
                override fun onAlertSilenceEnabledChange(enabled: Boolean) {
                    trySend(enabled)
                }
            }
        columbusSettings.registerColumbusSettingsChangeListener(listener)
        send(withContext(bgContext) { columbusSettings.silenceAlertsEnabled() })
        awaitClose { columbusSettings.unregisterColumbusSettingsChangeListener(listener) }
    }
    private var collectSettingJob: Job? = null

    init {
        delegate.initialize(this, ::onActivate, ::onDeactivate)
        delegate.start()
    }

    private fun onActivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                if (collectSettingJob == null) {
                    collectSettingJob =
                        delegate.scope.launch(mainContext) {
                            silenceAlertsEnabled.collect(::onSilenceAlertsEnabledChange)
                        }
                }
            }
        }
    }

    private fun onDeactivate() {
        delegate.scope.launch(mainContext) {
            mutex.withLock {
                collectSettingJob?.cancel()
                collectSettingJob = null
            }
        }
    }

    private fun onSilenceAlertsEnabledChange(enabled: Boolean) {
        delegate.setState(
            if (enabled) Gate.State.Open() else Gate.State.Closed("Silence alerts disabled")
        )
    }

    override fun toString(): String = delegate.description
}
