/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.repository

import android.graphics.Color
import android.hardware.display.BrightnessRangeOverrideRequest
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.os.RemoteException
import android.os.ServiceManager
import android.os.SystemClock
import android.os.SystemProperties
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.data.repository.DeviceEntryFaceAuthRepository
import com.android.systemui.deviceentry.shared.model.ErrorFaceAuthenticationStatus
import com.android.systemui.deviceentry.shared.model.FailedFaceAuthenticationStatus
import com.android.systemui.deviceentry.shared.model.SuccessFaceAuthenticationStatus
import com.android.systemui.lifecycle.Activatable
import com.android.systemui.lifecycle.ExclusiveActivatable
import com.android.systemui.settings.DisplayTracker
import com.android.systemui.statusbar.commandline.CommandRegistry
import com.android.systemui.statusbar.commandline.ParseableCommand
import com.android.systemui.statusbar.commandline.Type
import com.google.android.systemui.keyguard.shared.model.FaceAuthLowLightDeviceState
import com.google.hardware.biometrics.face.FeatureState
import com.google.hardware.biometrics.face.IBlockingUi
import com.google.hardware.biometrics.face.IFaceExt
import dagger.Lazy
import java.io.PrintWriter
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Connects to the face HAL extension, which asks SystemUI to light up the screen for face
 * authentication in low light.
 */
interface FaceAuthLowLightRepository : Activatable {
    val isVisible: StateFlow<Boolean>
    val color: StateFlow<Int>
    val alpha: StateFlow<Float>
    val rampSpeedMs: StateFlow<Int>

    // ??? Stock inlines this into its only caller; the name of this overload is not recoverable.
    suspend fun trySendingDeviceStateToFaceHal(deviceState: FaceAuthLowLightDeviceState)
}

@SysUISingleton
class FaceAuthLowLightRepositoryImpl
@Inject
constructor(
    @Background private val backgroundScope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    private val commandRegistry: Lazy<CommandRegistry>,
    private val displayManager: Lazy<DisplayManager>,
    private val displayTracker: Lazy<DisplayTracker>,
    private val faceAuthRepository: DeviceEntryFaceAuthRepository,
) : ExclusiveActivatable(), FaceAuthLowLightRepository {

    private val _isVisible = MutableStateFlow(false)
    override val isVisible: StateFlow<Boolean> = _isVisible.asStateFlow()

    private val _color = MutableStateFlow(DEFAULT_COLOR)
    override val color: StateFlow<Int> = _color.asStateFlow()

    private val _alpha = MutableStateFlow(DEFAULT_ALPHA)
    override val alpha: StateFlow<Float> = _alpha.asStateFlow()

    private val _rampSpeedMs = MutableStateFlow(DEFAULT_RAMP_SPEED_MS)
    override val rampSpeedMs: StateFlow<Int> = _rampSpeedMs.asStateFlow()

    private var faceHalBinder: IBinder? = null
    private var lastDeviceState: FaceAuthLowLightDeviceState? = null
    private var earlyExitAnimationJob: Job? = null

    private val blockingUi by lazy {
        object : IBlockingUi.Stub() {
                override fun startIllumination(
                    args: IBlockingUi.StartIlluminationArgs
                ): IBlockingUi.StartIlluminationResponse {
                    if (!isActiveIlluminationEnabled) {
                        Log.d(TAG, "startIllumination ignored: Active Illumination is disabled")
                        return IBlockingUi.StartIlluminationResponse().apply {
                            startedMs = -1
                            finishedMs = -1
                        }
                    }

                    val startedMs = SystemClock.elapsedRealtime()
                    Log.d(
                        TAG,
                        "startIllumination brightnessRequested=${args.nits}" +
                            " colorRequested=${args.dominantColor}" +
                            " alphaRequested=${args.alpha}" +
                            " rampSpeedMsRequested=${args.rampSpeedMs}",
                    )
                    cancelEarlyExitAnimationJob()

                    val startAnimationResult = CompletableFuture<StartAnimationResult>()
                    backgroundScope.launch {
                        try {
                            startAnimationResult.complete(
                                withTimeout(ANIMATION_TIMEOUT) { startAnimation(args) }
                            )
                        } catch (e: Exception) {
                            startAnimationResult.completeExceptionally(e)
                            cancelEarlyExitAnimationJob()
                        }
                    }
                    earlyExitAnimationJob = backgroundScope.launch {
                        try {
                            faceAuthRepository.authenticationStatus.first {
                                it is SuccessFaceAuthenticationStatus ||
                                    it is FailedFaceAuthenticationStatus ||
                                    it is ErrorFaceAuthenticationStatus
                            }
                            Log.d(TAG, "Try cancelling animation early")
                            cancelAnimation()
                        } finally {
                            cancelEarlyExitAnimationJob()
                        }
                    }

                    var finishedMs = -1L
                    try {
                        finishedMs =
                            startAnimationResult
                                .get(ANIMATION_TIMEOUT.inWholeMilliseconds, TimeUnit.MILLISECONDS)
                                .animationStartedMs
                    } catch (e: Exception) {
                        if (e is TimeoutException || e.cause is TimeoutCancellationException) {
                            Log.e(TAG, "Failsafe triggered: Animation timed out", e)
                        } else {
                            Log.e(TAG, "Animation failed", e)
                        }
                    }
                    return IBlockingUi.StartIlluminationResponse().apply {
                        this.startedMs = startedMs
                        this.finishedMs = finishedMs
                    }
                }

                override fun cancelIllumination() {
                    Log.d(TAG, "cancelIllumination received via IBlockingUi")
                    cancelAnimation()
                }
            }
            .apply { markVintfStability() }
    }

    private val updateDeviceStateCallback by lazy {
        object : IFaceExt.IRegisterUiCb.Stub() {
                // ??? The parameter name is not recoverable; stock ignores it.
                override fun onFinish(response: IFaceExt.IRegisterUiCb.FinishResponse?) {
                    Log.d(TAG, "IRegisterUiCb deviceState update onFinish")
                }
            }
            .apply { markVintfStability() }
    }

    override suspend fun onActivated() {
        commandRegistry.get().registerCommand("face-low-light") { FaceLowLightCommand() }
        connectToFaceHal()
    }

    override suspend fun trySendingDeviceStateToFaceHal(deviceState: FaceAuthLowLightDeviceState) {
        lastDeviceState = deviceState
        Log.d(TAG, "trySendingDeviceStateToFaceHal")
        trySendingDeviceStateToFaceHal(deviceState, updateDeviceStateCallback)
    }

    private fun connectToFaceHal() {
        backgroundScope.launch {
            var isReconnecting = false
            while (true) {
                if (!isActiveIlluminationEnabled) {
                    delay(FACE_HAL_RECONNECT_DELAY)
                    continue
                }
                if (isReconnecting) {
                    Log.e(TAG, "Reconnecting to Face HAL in $FACE_HAL_RECONNECT_DELAY.")
                    delay(FACE_HAL_RECONNECT_DELAY)
                }
                isReconnecting = true

                val binder = ServiceManager.checkService(FACE_HAL_SERVICE)
                if (binder == null) {
                    Log.d(TAG, "IFace is null.")
                    continue
                }
                val extension = binder.extension
                if (extension == null) {
                    Log.d(TAG, "IFaceExt is null.")
                    continue
                }
                faceHalBinder = extension

                val uiRegistration = CompletableDeferred<Unit>()
                val cb =
                    object : IFaceExt.IRegisterUiCb.Stub() {
                            // ??? The parameter name is not recoverable; stock ignores it.
                            override fun onFinish(
                                response: IFaceExt.IRegisterUiCb.FinishResponse?
                            ) {
                                Log.d(TAG, "IRegisterUiCb connectToFaceHal onFinish")
                                uiRegistration.complete(Unit)
                            }
                        }
                        .apply { markVintfStability() }
                Log.d(TAG, "Calling connectToFaceHal registerUi")
                try {
                    trySendingDeviceStateToFaceHal(lastDeviceState, cb)
                } catch (e: RemoteException) {
                    Log.d(TAG, "Failed to call registerUi", e)
                    continue
                }

                val uiRegistrationReceipt =
                    withTimeoutOrNull(REGISTER_UI_TIMEOUT) { uiRegistration.await() }
                if (uiRegistrationReceipt == null) {
                    Log.e(TAG, "registerUi timed out after $REGISTER_UI_TIMEOUT.")
                    continue
                }

                suspendCancellableCoroutine<Unit> { continuation ->
                    val deathRecipient = IBinder.DeathRecipient {
                        Log.e(TAG, "Face HAL died.")
                        if (continuation.isActive) {
                            continuation.resume(Unit)
                        }
                    }
                    binder.linkToDeath(deathRecipient, 0)
                    continuation.invokeOnCancellation { binder.unlinkToDeath(deathRecipient, 0) }
                }
            }
        }
    }

    private suspend fun trySendingDeviceStateToFaceHal(
        deviceState: FaceAuthLowLightDeviceState?,
        callback: IFaceExt.IRegisterUiCb,
    ) {
        withContext(backgroundDispatcher) {
            val binder =
                faceHalBinder
                    ?: return@withContext Log.d(
                        TAG,
                        "Failed to call registerUi with $deviceState. faceHalBinder is null",
                    )
            val faceExt = IFaceExt.Stub.asInterface(binder)
            Log.d(TAG, "Calling registerUi with deviceState $deviceState")
            val args =
                IFaceExt.RegisterUiArgs().apply {
                    blockingUi =
                        if (isActiveIlluminationEnabled)
                            this@FaceAuthLowLightRepositoryImpl.blockingUi
                        else null
                    if (deviceState != null) {
                        drivingState = deviceState.isDriving.toFeatureState()
                        dndState = deviceState.isManualDndModeActive.toFeatureState()
                        bedtimeState = deviceState.isBedtimeModeActive.toFeatureState()
                        colorInversionState = deviceState.isColorInversionActive.toFeatureState()
                        nightLightState = deviceState.isNightLightActive.toFeatureState()
                        grayscaleState = deviceState.isGrayscaleActive.toFeatureState()
                    }
                }
            faceExt.registerUi(args, callback)
        }
    }

    private fun startAnimation(args: IBlockingUi.StartIlluminationArgs): StartAnimationResult {
        val nits = args.nits
        val dominantColor = args.dominantColor
        val alpha = if (args.alpha > 0f) args.alpha else DEFAULT_ALPHA
        val rampSpeedMs = if (args.rampSpeedMs > 0) args.rampSpeedMs else DEFAULT_RAMP_SPEED_MS
        val clampedNits = nits.coerceIn(0f, MAX_BRIGHTNESS_NITS)
        val clampedAlpha = alpha.coerceIn(0f, 1f)
        val clampedRampSpeedMs = rampSpeedMs.coerceIn(MIN_RAMP_SPEED_MS, MAX_RAMP_SPEED_MS)

        _color.value = dominantColor
        _alpha.value = clampedAlpha
        _rampSpeedMs.value = clampedRampSpeedMs
        _isVisible.value = true

        val dynamicAnimateOutDelay = dynamicAnimateOutDelay(clampedRampSpeedMs)
        setMinimumBrightness(clampedNits, brightnessRampMs(clampedRampSpeedMs))
        val animationStartedMs = SystemClock.elapsedRealtime()
        earlyExitAnimationJob = backgroundScope.launch {
            delay(dynamicAnimateOutDelay)
            cancelAnimation()
        }
        return StartAnimationResult(animationStartedMs)
    }

    private fun cancelAnimation() {
        cancelEarlyExitAnimationJob()
        resetBrightness()
        _isVisible.value = false
    }

    private fun cancelEarlyExitAnimationJob() {
        earlyExitAnimationJob?.cancel()
        earlyExitAnimationJob = null
    }

    // Stock passes the nits boxed (likely a nullable parameter whose null path R8 dropped); every
    // caller passes a value.
    private fun setMinimumBrightness(nits: Float, rampUpMs: Long) {
        Log.d(TAG, "applying screen brightness (nits): $nits rampUpMs: $rampUpMs")
        setBrightness(nits, rampUpMs)
    }

    // ??? Stock inlines this; the name comes from its log message.
    private fun resetBrightness() {
        Log.d(TAG, "resetBrightness")
        setBrightness(BrightnessRangeOverrideRequest.BRIGHTNESS_UNSET, RESET_BRIGHTNESS_DURATION_MS)
    }

    private fun setBrightness(brightness: Float, animationDurationMs: Long) {
        displayManager
            .get()
            .setBrightnessRangeOverride(
                displayTracker.get().defaultDisplayId,
                BrightnessRangeOverrideRequest.Builder(
                        BrightnessRangeOverrideRequest.REASON_USER_AUTHENTICATION
                    )
                    .setMinBrightness(brightness)
                    .setBrightnessUnit(DisplayManager.BRIGHTNESS_UNIT_NITS)
                    .setAnimationDurationMillis(animationDurationMs)
                    .build(),
            )
    }

    private data class StartAnimationResult(val animationStartedMs: Long)

    inner class FaceLowLightCommand :
        ParseableCommand("face-low-light", "Controls face auth low light animation") {
        private val playCmd by subCommand(PlayCommand())
        private val resetCmd by subCommand(ResetCommand())

        override fun execute(pw: PrintWriter) {
            when {
                playCmd != null -> playCmd?.execute(pw)
                resetCmd != null -> resetCmd?.execute(pw)
                else -> help(pw)
            }
        }

        inner class PlayCommand : ParseableCommand("play", "Play low light animation") {
            private val brightness by
                param(
                    longName = "brightness",
                    shortName = "b",
                    description =
                        "Minimum brightness in nits. Defaults to $DEFAULT_BRIGHTNESS_NITS.",
                    valueParser = Type.Float,
                )
            private val colorString by
                param(
                    longName = "color",
                    shortName = "c",
                    description = "Animation color (hex/int/name). Default $DEFAULT_COLOR.",
                    valueParser = Type.String,
                )
            private val alphaVal by
                param(
                    longName = "alpha",
                    shortName = "a",
                    description = "Animation alpha. Default $DEFAULT_ALPHA.",
                    valueParser = Type.Float,
                )
            private val speedVal by
                param(
                    longName = "speed",
                    shortName = "s",
                    description = "Animation speed in ms. Default $DEFAULT_RAMP_SPEED_MS.",
                    valueParser = Type.Int,
                )
            private val earlyCancelTime by
                param(
                    longName = "cancel-time",
                    shortName = "t",
                    description = "Early cancellation time in ms. Default $ANIMATE_OUT_DELAY.",
                    valueParser = Type.Int,
                )

            override fun execute(pw: PrintWriter) {
                val brightness =
                    (brightness ?: DEFAULT_BRIGHTNESS_NITS).coerceIn(0f, MAX_BRIGHTNESS_NITS)
                val color = colorString?.let { parseColor(it) } ?: DEFAULT_COLOR
                val alpha = (alphaVal ?: DEFAULT_ALPHA).coerceIn(0f, 1f)
                val speed =
                    (speedVal ?: DEFAULT_RAMP_SPEED_MS).coerceIn(
                        MIN_RAMP_SPEED_MS,
                        MAX_RAMP_SPEED_MS,
                    )
                val t = earlyCancelTime

                pw.println("Playing animation with...")
                pw.println("- Minimum brightness: $brightness (nits).")
                pw.println("- Animation color: $color.")
                pw.println("- Animation alpha: $alpha.")
                pw.println("- Animation speed: ${speed}ms.")

                _color.value = color
                _alpha.value = alpha
                _rampSpeedMs.value = speed
                val dynamicAnimateOutDelay = dynamicAnimateOutDelay(speed)
                setMinimumBrightness(brightness, brightnessRampMs(speed))
                if (t != null) {
                    pw.println("- Early cancellation time: ${t}ms.")
                }
                _isVisible.value = true

                cancelEarlyExitAnimationJob()
                earlyExitAnimationJob = backgroundScope.launch {
                    delay(t?.milliseconds ?: dynamicAnimateOutDelay)
                    cancelAnimation()
                }
            }
        }

        inner class ResetCommand :
            ParseableCommand("reset", "Reset low light animation state and brightness") {
            override fun execute(pw: PrintWriter) {
                _isVisible.value = false
                cancelEarlyExitAnimationJob()
                resetBrightness()
                _color.value = DEFAULT_COLOR
                _alpha.value = DEFAULT_ALPHA
                _rampSpeedMs.value = DEFAULT_RAMP_SPEED_MS
                pw.println("Low light animation reset.")
            }
        }
    }

    private companion object {
        const val TAG = "FaceAuthLowLightRepo"

        val ANIMATION_TIMEOUT = 3000.milliseconds
        val ANIMATE_OUT_DELAY = ANIMATE_OUT_DELAY_MS.milliseconds
        val FACE_HAL_RECONNECT_DELAY = 3000.milliseconds
        val REGISTER_UI_TIMEOUT = 1000.milliseconds

        // ??? Stock folds the constants below; their names are reconstructed.
        const val FACE_HAL_SERVICE = "android.hardware.biometrics.face.IFace/default"
        const val ACTIVE_ILLUMINATION_ENABLED_PROP =
            "persist.com.google.hardware.biometrics.face.exp1.enabled"

        const val DEFAULT_COLOR = -5689
        const val DEFAULT_ALPHA = 0.88f
        const val DEFAULT_RAMP_SPEED_MS = 600
        const val DEFAULT_BRIGHTNESS_NITS = 1000f
        const val MAX_BRIGHTNESS_NITS = 4000f
        const val MIN_RAMP_SPEED_MS = 100
        const val MAX_RAMP_SPEED_MS = 5000
        const val ANIMATE_OUT_DELAY_MS = 625L
        const val BRIGHTNESS_RAMP_MS = 525L
        const val MIN_DYNAMIC_DURATION_MS = 100L
        const val MAX_DYNAMIC_DURATION_MS = 10000L
        const val RESET_BRIGHTNESS_DURATION_MS = 400L

        // ??? Name not recoverable; stock reads the property on every use.
        val isActiveIlluminationEnabled: Boolean
            get() = SystemProperties.getBoolean(ACTIVE_ILLUMINATION_ENABLED_PROP, false)

        // ??? The helpers below are inlined in stock; their names are not recoverable.
        fun dynamicAnimateOutDelay(rampSpeedMs: Int): Duration =
            (rampSpeedMs - DEFAULT_RAMP_SPEED_MS + ANIMATE_OUT_DELAY_MS)
                .coerceIn(MIN_DYNAMIC_DURATION_MS, MAX_DYNAMIC_DURATION_MS)
                .milliseconds

        fun brightnessRampMs(rampSpeedMs: Int): Long =
            (rampSpeedMs - DEFAULT_RAMP_SPEED_MS + BRIGHTNESS_RAMP_MS).coerceIn(
                MIN_DYNAMIC_DURATION_MS,
                MAX_DYNAMIC_DURATION_MS,
            )

        fun parseColor(colorString: String): Int? {
            val color = colorString.trim().removeSurrounding("'").removeSurrounding("\"")
            return try {
                Color.parseColor(color)
            } catch (e: IllegalArgumentException) {
                color.toLongOrNull()?.toInt()
                    ?: color.removePrefix("0x").removePrefix("#").toUIntOrNull(16)?.toInt()
            }
        }
    }
}

fun Boolean?.toFeatureState(): Byte =
    when (this) {
        true -> FeatureState.ENABLED
        false -> FeatureState.DISABLED
        null -> FeatureState.UNKNOWN
    }
