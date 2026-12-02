/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.HandlerExecutor
import android.os.UserHandle
import android.util.Log
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met while no media session of any user is playing. */
class TimeoutToDockUserMediaCondition
@Inject
constructor(
    @Application scope: CoroutineScope,
    private val mediaSessionManager: MediaSessionManager,
) : Condition(scope), MediaSessionManager.OnActiveSessionsChangedListener {

    private val mediaControllers = mutableListOf<MediaController>()

    private val mediaControllerCallback =
        object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                updatePlaybackState()
            }
        }

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        if (shouldLog()) Log.d(tag, "start()")
        onActiveSessionsChanged(mediaSessionManager.getActiveSessionsForUser(null, UserHandle.ALL))
        mediaSessionManager.addOnActiveSessionsChangedListener(
            null,
            UserHandle.ALL,
            HandlerExecutor(Handler()),
            this,
        )
    }

    override fun stop() {
        if (shouldLog()) Log.d(tag, "stop()")
        mediaSessionManager.removeOnActiveSessionsChangedListener(this)
        mediaControllers.forEach { it.unregisterCallback(mediaControllerCallback) }
    }

    override fun onActiveSessionsChanged(controllers: List<MediaController>?) {
        if (shouldLog()) {
            Log.d(tag, "onActiveSessionsChanged : ${controllers!!.size}")
            for (i in controllers.indices) {
                Log.d(
                    tag,
                    "Active session $i : ${controllers[i].packageName} ${controllers[i].tag}",
                )
            }
        }
        mediaControllers.forEach { it.unregisterCallback(mediaControllerCallback) }
        mediaControllers.clear()
        if (controllers != null) mediaControllers.addAll(controllers)
        mediaControllers.forEach { it.registerCallback(mediaControllerCallback) }
        if (mediaControllers.isEmpty()) {
            updateCondition(true)
        } else {
            updatePlaybackState()
        }
    }

    private fun updatePlaybackState() {
        if (shouldLog()) Log.d(tag, "updatePlaybackState")
        updateCondition(
            mediaControllers.none { controller ->
                val playbackState = controller.playbackState
                if (shouldLog()) Log.d(tag, "Active session : state = ${playbackState?.state}")
                playbackState?.state == PlaybackState.STATE_PLAYING
            }
        )
    }
}
