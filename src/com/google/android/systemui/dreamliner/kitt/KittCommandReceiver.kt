/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreamliner.kitt

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.UserHandle
import android.service.dreams.IDreamManager
import android.util.Log
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.shared.model.StatusBarState
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.util.time.SystemClock
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@SysUISingleton
class KittCommandReceiver
@Inject
constructor(
    private val clock: SystemClock,
    private val dreamManager: IDreamManager,
    private val powerManager: PowerManager,
    private val broadcastDispatcher: BroadcastDispatcher,
    @Background private val backgroundScope: CoroutineScope,
    powerInteractorProvider: Provider<PowerInteractor>,
    keyguardInteractorProvider: Provider<KeyguardInteractor>,
) : BroadcastReceiver() {
    // Never read in stock either.
    private val powerInteractor by lazy { powerInteractorProvider.get() }
    private val keyguardInteractor by lazy { keyguardInteractorProvider.get() }

    private val intentFilter =
        IntentFilter().apply {
            addAction(ACTION_TURN_OFF_DREAM)
            addAction(ACTION_START_DREAM)
            addAction(ACTION_WAKE_UP_DREAM)
        }

    // ??? Name: stock inlines this into DockObserver.
    fun register() {
        broadcastDispatcher.registerReceiver(
            this,
            intentFilter,
            user = UserHandle.ALL,
            permission = PERMISSION_WIRELESS_CHARGER_STATUS,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "onReceive, action=${intent.action}")
        backgroundScope.launch {
            try {
                when (intent.action) {
                    ACTION_START_DREAM ->
                        if (!keyguardInteractor.isDreaming.value) {
                            dreamManager.dream()
                        }
                    ACTION_WAKE_UP_DREAM ->
                        if (keyguardInteractor.isDreaming.value) {
                            dreamManager.awaken()
                        }
                    ACTION_TURN_OFF_DREAM -> turnOffDream()
                }
            } catch (e: Exception) {
                Log.w(TAG, "failed to handle command", e)
            }
        }
    }

    private fun turnOffDream() {
        if (!powerManager.isInteractive) {
            return
        }
        if (
            keyguardInteractor.isDreaming.value ||
                keyguardInteractor.statusBarState.value == StatusBarState.KEYGUARD
        ) {
            Log.d(TAG, "going to sleep for turning off dream")
            powerManager.goToSleep(clock.uptimeMillis())
        }
    }

    companion object {
        private const val TAG = "KittCommandReceiver"
        private const val PERMISSION_WIRELESS_CHARGER_STATUS =
            "com.google.android.systemui.permission.WIRELESS_CHARGER_STATUS"
        private const val ACTION_START_DREAM =
            "com.google.android.systemui.dreamliner.action.START_DREAM"
        private const val ACTION_WAKE_UP_DREAM =
            "com.google.android.systemui.dreamliner.action.WAKE_UP_DREAM"
        private const val ACTION_TURN_OFF_DREAM =
            "com.google.android.systemui.dreamliner.action.TURN_OFF_DREAM"
    }
}
