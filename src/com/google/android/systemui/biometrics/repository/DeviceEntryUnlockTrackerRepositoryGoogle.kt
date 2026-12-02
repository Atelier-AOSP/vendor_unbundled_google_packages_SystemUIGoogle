/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics.repository

import android.hardware.biometrics.AuthenticationStateListener
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricRequestConstants.REASON_AUTH_KEYGUARD
import android.hardware.biometrics.events.AuthenticationAcquiredInfo
import android.hardware.biometrics.events.AuthenticationErrorInfo
import android.hardware.biometrics.events.AuthenticationFailedInfo
import android.hardware.biometrics.events.AuthenticationHelpInfo
import android.hardware.biometrics.events.AuthenticationStartedInfo
import android.hardware.biometrics.events.AuthenticationStoppedInfo
import android.hardware.biometrics.events.AuthenticationSucceededInfo
import android.provider.Settings
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.KeyguardUnlockAnimationController
import com.android.systemui.util.kotlin.emitOnStart
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.biometrics.DeviceEntryUnlockEvent
import com.google.android.systemui.biometrics.DeviceEntryUnlockStage
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn

/** Device entry (keyguard) authentication and unlock animation events. */
@SysUISingleton
class DeviceEntryUnlockTrackerRepositoryGoogle
@Inject
constructor(
    @Background scope: CoroutineScope,
    private val biometricManager: BiometricManager?,
    private val keyguardUnlockAnimationController: KeyguardUnlockAnimationController,
    secureSettings: SecureSettings,
) {
    val deviceEntryUnlockEvent: SharedFlow<DeviceEntryUnlockEvent> =
        conflatedCallbackFlow {
                val authenticationListener =
                    object : AuthenticationStateListener.Stub() {
                        override fun onAuthenticationAcquired(
                            authInfo: AuthenticationAcquiredInfo
                        ) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Acquired(
                                    DeviceEntryUnlockStage.HAL_ACQUISITION,
                                    authInfo.biometricSourceType,
                                    authInfo,
                                ),
                                TAG,
                                "onAuthenticationAcquired",
                            )
                        }

                        override fun onAuthenticationError(authInfo: AuthenticationErrorInfo) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Error(
                                    DeviceEntryUnlockStage.CANCELED,
                                    authInfo.biometricSourceType,
                                    authInfo,
                                ),
                                TAG,
                                "onAuthenticationError",
                            )
                        }

                        override fun onAuthenticationFailed(authInfo: AuthenticationFailedInfo) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Failed(
                                    DeviceEntryUnlockStage.FAILED,
                                    authInfo.biometricSourceType,
                                ),
                                TAG,
                                "onAuthenticationFailed",
                            )
                        }

                        override fun onAuthenticationHelp(authInfo: AuthenticationHelpInfo) {}

                        override fun onAuthenticationStarted(authInfo: AuthenticationStartedInfo) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Started(
                                    DeviceEntryUnlockStage.STARTED,
                                    authInfo.biometricSourceType,
                                ),
                                TAG,
                                "onAuthenticationStarted",
                            )
                        }

                        override fun onAuthenticationStopped(authInfo: AuthenticationStoppedInfo) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Stopped(
                                    DeviceEntryUnlockStage.STOPPED,
                                    authInfo.biometricSourceType,
                                ),
                                TAG,
                                "onAuthenticationStopped",
                            )
                        }

                        override fun onAuthenticationSucceeded(
                            authInfo: AuthenticationSucceededInfo
                        ) {
                            if (authInfo.requestReason != REASON_AUTH_KEYGUARD) return
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Succeeded(
                                    DeviceEntryUnlockStage.HAL_AUTHENTICATED,
                                    authInfo.biometricSourceType,
                                ),
                                TAG,
                                "onAuthenticationSucceeded",
                            )
                        }
                    }
                val keyguardUnlockAnimationListener =
                    object : KeyguardUnlockAnimationController.KeyguardUnlockAnimationListener {
                        override fun onUnlockAnimationStarted(
                            playingCannedAnimation: Boolean,
                            isWakeAndUnlockNotFromDream: Boolean,
                            unlockAnimationStartDelay: Long,
                            unlockAnimationDuration: Long,
                        ) {
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.ExitKeyguard(
                                    DeviceEntryUnlockStage.EXIT_KEYGUARD,
                                    null,
                                    DeviceEntryUnlockEvent.ExitKeyguardInfo(
                                        playingCannedAnimation,
                                        isWakeAndUnlockNotFromDream,
                                        unlockAnimationStartDelay,
                                        unlockAnimationDuration,
                                    ),
                                ),
                                TAG,
                                "onUnlockAnimationStarted",
                            )
                        }

                        override fun onUnlockAnimationFinished() {
                            trySendWithFailureLogging(
                                DeviceEntryUnlockEvent.Unlocked(
                                    DeviceEntryUnlockStage.UNLOCKED,
                                    null,
                                ),
                                TAG,
                                "onUnlockAnimationFinished",
                            )
                        }
                    }

                biometricManager?.registerAuthenticationStateListener(authenticationListener)
                keyguardUnlockAnimationController.addKeyguardUnlockAnimationListener(
                    keyguardUnlockAnimationListener
                )
                awaitClose {
                    biometricManager?.unregisterAuthenticationStateListener(authenticationListener)
                    keyguardUnlockAnimationController.removeKeyguardUnlockAnimationListener(
                        keyguardUnlockAnimationListener
                    )
                }
            }
            // ??? These operators are empty in stock: R8 strips Log.v calls
            // (-maximumremovedandroidloglevel 2), so what they logged is not recoverable.
            .onStart {}
            .onCompletion {}
            .onEach {}
            .shareIn(scope, SharingStarted.Lazily, replay = 1)

    /** Emits the setting key on start and on every change of the SFPS "unlock anytime" setting. */
    val sfpsUnlockAnytimeEnabled: Flow<String> =
        secureSettings
            .observerFlow(Settings.Secure.SFPS_PERFORMANT_AUTH_ENABLED)
            .emitOnStart()
            .map { Settings.Secure.SFPS_PERFORMANT_AUTH_ENABLED }

    private companion object {
        const val TAG = "DEUTrackerRepository"
    }
}
