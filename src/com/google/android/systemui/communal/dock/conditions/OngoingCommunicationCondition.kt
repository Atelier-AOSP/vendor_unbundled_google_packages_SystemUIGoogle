/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.media.AudioManager
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.shared.condition.Condition
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Met while no call or other communication session is ongoing. */
class OngoingCommunicationCondition
@Inject
constructor(
    private val audioManager: AudioManager,
    @Application private val coroutineScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @Background private val executor: Executor,
) : Condition(coroutineScope) {

    private var job: Job? = null

    private val audioModeListener =
        object : AudioManager.OnModeChangedListener {
            override fun onModeChanged(mode: Int) {
                updateCondition(mode == AudioManager.MODE_NORMAL)
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        audioManager.addOnModeChangedListener(executor, audioModeListener)
        job = coroutineScope.launch { updateCondition(getAudioMode() == AudioManager.MODE_NORMAL) }
    }

    override fun stop() {
        audioManager.removeOnModeChangedListener(audioModeListener)
        job?.cancel()
        job = null
    }

    private suspend fun getAudioMode(): Int =
        withContext(backgroundDispatcher) { audioManager.mode }
}
