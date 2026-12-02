/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy

import android.app.Service
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.flags.Flags
import com.google.android.systemui.columbus.actions.ActionCompat
import com.google.android.systemui.columbus.gates.ChargingStateGate
import com.google.android.systemui.columbus.gates.DeviceNotInteractiveGate
import com.google.android.systemui.columbus.gates.GateCompat
import com.google.android.systemui.columbus.gates.GateModule
import com.google.android.systemui.columbus.gates.KeyguardProximityGate
import com.google.android.systemui.columbus.gates.PowerSaveModeGate
import com.google.android.systemui.columbus.gates.QuickTapDisabledGate
import com.google.android.systemui.columbus.gates.ScreenTouchGate
import com.google.android.systemui.columbus.gates.SystemKeyPressGate
import com.google.android.systemui.columbus.gates.TelephonyOffHookGate
import com.google.android.systemui.columbus.gates.UsbStateChangeGate
import com.google.android.systemui.columbus.legacy.actions.DismissTimer
import com.google.android.systemui.columbus.legacy.actions.LaunchApp
import com.google.android.systemui.columbus.legacy.actions.LaunchOpa
import com.google.android.systemui.columbus.legacy.actions.LaunchOverview
import com.google.android.systemui.columbus.legacy.actions.ManageMedia
import com.google.android.systemui.columbus.legacy.actions.OpenNotificationShade
import com.google.android.systemui.columbus.legacy.actions.SettingsAction
import com.google.android.systemui.columbus.legacy.actions.SilenceCall
import com.google.android.systemui.columbus.legacy.actions.SnoozeAlarm
import com.google.android.systemui.columbus.legacy.actions.TakeScreenshot
import com.google.android.systemui.columbus.legacy.actions.ToggleFlashlight
import com.google.android.systemui.columbus.legacy.actions.UnpinNotifications
import com.google.android.systemui.columbus.legacy.actions.UserAction
import com.google.android.systemui.columbus.legacy.actions.UserSelectedAction
import com.google.android.systemui.columbus.legacy.feedback.FeedbackEffect
import com.google.android.systemui.columbus.legacy.feedback.HapticClick
import com.google.android.systemui.columbus.legacy.feedback.UserActivity
import com.google.android.systemui.columbus.legacy.gates.CameraVisibility
import com.google.android.systemui.columbus.legacy.gates.SetupWizard
import com.google.android.systemui.columbus.legacy.sensors.CHREGestureSensor
import com.google.android.systemui.columbus.legacy.sensors.CHREGestureSensorDelegator
import com.google.android.systemui.columbus.legacy.sensors.GestureSensor
import com.google.android.systemui.columbus.legacy.sensors.GestureSensorImpl
import com.google.android.systemui.columbus.legacy.sensors.config.LowSensitivitySettingAdjustment
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import javax.inject.Named

@Module(includes = [GateModule::class])
abstract class ColumbusModule {
    @Binds
    @IntoMap
    @ClassKey(ColumbusTargetRequestService::class)
    abstract fun bindColumbusTargetRequestService(service: ColumbusTargetRequestService): Service

    companion object {
        const val TRANSIENT_GATE_DURATION = "columbus_transient_gate_duration"
        const val BLOCKING_SYSTEM_KEYS = "columbus_blocking_system_keys"
        const val QUICK_TAP_INPUT_MONITOR = "columbus_input_monitor"
        const val FULLSCREEN_ACTIONS = "columbus_fullscreen_actions"
        const val SETUP_WIZARD_EXCEPTIONS = "columbus_setup_wizard_exceptions"
        const val USER_SELECTABLE_ACTIONS = "columbus_user_selectable_actions"
        const val COLUMBUS_ACTIONS = "columbus_actions"
        const val COLUMBUS_EFFECTS = "columbus_effects"
        const val COLUMBUS_GATES = "columbus_gates"
        const val COLUMBUS_SOFT_GATES = "columbus_soft_gates"

        private const val TAG = "Columbus/Module"

        @Provides
        @JvmStatic
        @Named(FULLSCREEN_ACTIONS)
        fun provideFullscreenActions(
            dismissTimer: DismissTimer,
            snoozeAlarm: SnoozeAlarm,
            silenceCall: SilenceCall,
            settingsAction: SettingsAction,
        ): List<@JvmSuppressWildcards ActionCompat> =
            listOf(dismissTimer, snoozeAlarm, silenceCall, settingsAction)

        @Provides
        @JvmStatic
        @Named(SETUP_WIZARD_EXCEPTIONS)
        fun provideSetupWizardExceptions(
            settingsAction: SettingsAction
        ): Set<@JvmSuppressWildcards ActionCompat> = setOf(settingsAction)

        @Provides
        @JvmStatic
        @Named(USER_SELECTABLE_ACTIONS)
        fun provideUserSelectableActions(
            launchOpa: LaunchOpa,
            manageMedia: ManageMedia,
            takeScreenshot: TakeScreenshot,
            launchOverview: LaunchOverview,
            openNotificationShade: OpenNotificationShade,
            launchApp: LaunchApp,
            toggleFlashlight: ToggleFlashlight,
        ): Map<String, @JvmSuppressWildcards UserAction> =
            mapOf(
                "assistant" to launchOpa,
                "media" to manageMedia,
                "screenshot" to takeScreenshot,
                "overview" to launchOverview,
                "notifications" to openNotificationShade,
                "launch" to launchApp,
                "flashlight" to toggleFlashlight,
            )

        @Provides
        @JvmStatic
        @Named(COLUMBUS_ACTIONS)
        fun provideColumbusActions(
            @Named(FULLSCREEN_ACTIONS) fullscreenActions: List<@JvmSuppressWildcards ActionCompat>,
            unpinNotifications: UnpinNotifications,
            userSelectedAction: UserSelectedAction,
        ): List<@JvmSuppressWildcards ActionCompat> =
            fullscreenActions + unpinNotifications + userSelectedAction

        @Provides
        @JvmStatic
        @Named(COLUMBUS_EFFECTS)
        fun provideColumbusEffects(
            hapticClick: HapticClick,
            userActivity: UserActivity,
        ): Set<@JvmSuppressWildcards FeedbackEffect> = setOf(hapticClick, userActivity)

        @Provides
        @JvmStatic
        @Named(COLUMBUS_GATES)
        fun provideColumbusGates(
            @QuickTapDisabledGate quickTapDisabled: GateCompat,
            @KeyguardProximityGate keyguardProximity: GateCompat,
            setupWizard: SetupWizard,
            @TelephonyOffHookGate telephonyOffHook: GateCompat,
            cameraVisibility: CameraVisibility,
            @PowerSaveModeGate powerSaveMode: GateCompat,
            @DeviceNotInteractiveGate deviceNotInteractive: GateCompat,
        ): Set<@JvmSuppressWildcards GateCompat> =
            setOf(
                quickTapDisabled,
                keyguardProximity,
                setupWizard,
                telephonyOffHook,
                cameraVisibility,
                powerSaveMode,
                deviceNotInteractive,
            )

        @Provides
        @JvmStatic
        @Named(COLUMBUS_SOFT_GATES)
        fun provideColumbusSoftGates(
            @ChargingStateGate chargingState: GateCompat,
            @UsbStateChangeGate usbStateChange: GateCompat,
            @SystemKeyPressGate systemKeyPress: GateCompat,
            @ScreenTouchGate screenTouch: GateCompat,
        ): Set<@JvmSuppressWildcards GateCompat> =
            setOf(chargingState, usbStateChange, systemKeyPress, screenTouch)

        @Provides
        @JvmStatic
        @SysUISingleton
        fun provideGestureAdjustments(
            lowSensitivitySettingAdjustment: LowSensitivitySettingAdjustment
        ): List<@JvmSuppressWildcards LowSensitivitySettingAdjustment> =
            listOf(lowSensitivitySettingAdjustment)

        @Provides
        @JvmStatic
        @SysUISingleton
        fun provideGestureSensor(
            context: Context,
            columbusSettings: ColumbusSettings,
            featureFlags: FeatureFlags,
            chreGestureSensor: Lazy<CHREGestureSensor>,
            chreGestureSensorDelegator: Lazy<CHREGestureSensorDelegator>,
            gestureSensorImpl: Lazy<GestureSensorImpl>,
        ): GestureSensor =
            when {
                columbusSettings.useApSensor() ||
                    !context.packageManager.hasSystemFeature(
                        PackageManager.FEATURE_CONTEXT_HUB
                    ) -> {
                    Log.i(TAG, "Creating AP sensor")
                    gestureSensorImpl.get()
                }
                featureFlags.isEnabled(Flags.QUICK_TAP_IN_PCC) -> {
                    Log.i(TAG, "Creating CHRE sensor delegator")
                    chreGestureSensorDelegator.get()
                }
                else -> {
                    Log.i(TAG, "Creating CHRE sensor")
                    chreGestureSensor.get()
                }
            }
    }
}
