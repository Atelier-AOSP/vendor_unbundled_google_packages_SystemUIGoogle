/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreamliner.kitt

import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import javax.inject.Inject
import javax.inject.Provider
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

@SysUISingleton
class KittSessionStateRepositoryImpl
@Inject
constructor(
    private val secureSettings: SecureSettings,
    private val keyguardInteractor: Provider<KeyguardInteractor>,
    @Background private val backgroundContext: CoroutineContext,
) : KittSessionStateRepository {

    override fun createShouldPauseFlow(userId: Int): Flow<Boolean> =
        flowOf(Unit).flatMapLatest {
            Log.d(TAG, "createShouldPauseFlow($userId)")
            observeChargingSessionActive(userId)
                .flatMapLatest { isActive ->
                    if (isActive) {
                        combine(
                            observeReadyForTemporaryUnbindState(userId),
                            keyguardInteractor.get().isKeyguardDismissible,
                        ) { isReadyForTemporaryUnbind, isKeyguardDismissible ->
                            isReadyForTemporaryUnbind && isKeyguardDismissible
                        }
                    } else {
                        flowOf(false)
                    }
                }
                .distinctUntilChanged()
                .onCompletion {
                    Log.d(TAG, "createShouldPauseFlow($userId) completed", it)
                    clearDreamlinerChargingSessionActive(userId)
                    clearReadyForTemporaryUnbindState(userId)
                }
        }

    override fun setDreamlinerChargingSessionActive(userId: Int) {
        Log.d(TAG, "setDreamlinerChargingSessionActive($userId)")
        secureSettings.putIntForUser(DL_CHARGING_SESSION_ACTIVE, 1, userId)
    }

    override fun clearDreamlinerChargingSessionActive(userId: Int) {
        Log.d(TAG, "clearDreamlinerChargingSessionActive($userId)")
        secureSettings.putIntForUser(DL_CHARGING_SESSION_ACTIVE, 0, userId)
    }

    override fun clearReadyForTemporaryUnbindState(userId: Int) {
        Log.d(TAG, "clearReadyForTemporaryUnbindState($userId)")
        secureSettings.putIntForUser(DL_READY_FOR_TEMPORARY_UNBIND, 0, userId)
    }

    private suspend fun observeChargingSessionActive(userId: Int): Flow<Boolean> =
        withContext(backgroundContext) {
            Log.d(TAG, "observeChargingSessionActive($userId)")
            secureSettings
                .observerFlow(userId, DL_CHARGING_SESSION_ACTIVE)
                .onStart { emit(Unit) }
                .map { secureSettings.getIntForUser(DL_CHARGING_SESSION_ACTIVE, 0, userId) == 1 }
                .distinctUntilChanged()
        }

    private suspend fun observeReadyForTemporaryUnbindState(userId: Int): Flow<Boolean> =
        withContext(backgroundContext) {
            Log.d(TAG, "observeReadyForTemporaryUnbindState($userId)")
            secureSettings
                .observerFlow(userId, DL_READY_FOR_TEMPORARY_UNBIND)
                .onStart { emit(Unit) }
                .map { secureSettings.getIntForUser(DL_READY_FOR_TEMPORARY_UNBIND, 0, userId) == 1 }
                .distinctUntilChanged()
        }

    private companion object {
        const val TAG = "DLSessionState"
        const val DL_CHARGING_SESSION_ACTIVE = "DL_CHARGING_SESSION_ACTIVE"
        const val DL_READY_FOR_TEMPORARY_UNBIND = "DL_READY_FOR_TEMPORARY_UNBIND"
    }
}
