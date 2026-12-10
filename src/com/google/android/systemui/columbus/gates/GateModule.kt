/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.gates

import android.content.Context
import android.view.Display
import android.view.KeyEvent
import com.android.systemui.shared.system.InputMonitorCompat
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.BLOCKING_SYSTEM_KEYS
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.QUICK_TAP_INPUT_MONITOR
import com.google.android.systemui.columbus.legacy.ColumbusModule.Companion.TRANSIENT_GATE_DURATION as TRANSIENT_GATE_DURATION_MS
import com.google.android.systemui.columbus.legacy.gates.ChargingState as LegacyChargingState
import com.google.android.systemui.columbus.legacy.gates.FlagEnabled
import com.google.android.systemui.columbus.legacy.gates.KeyguardProximity as LegacyKeyguardProximity
import com.google.android.systemui.columbus.legacy.gates.KeyguardVisibility
import com.google.android.systemui.columbus.legacy.gates.PowerSaveState
import com.google.android.systemui.columbus.legacy.gates.PowerState
import com.google.android.systemui.columbus.legacy.gates.Proximity
import com.google.android.systemui.columbus.legacy.gates.ScreenTouch as LegacyScreenTouch
import com.google.android.systemui.columbus.legacy.gates.SilenceAlertsDisabled as LegacySilenceAlertsDisabled
import com.google.android.systemui.columbus.legacy.gates.SystemKeyPress as LegacySystemKeyPress
import com.google.android.systemui.columbus.legacy.gates.TelephonyActivity
import com.google.android.systemui.columbus.legacy.gates.UsbState
import com.google.android.systemui.columbus.util.DefaultStatefulDelegate
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.multibindings.ElementsIntoSet
import javax.inject.Named
import javax.inject.Qualifier
import kotlin.time.Duration.Companion.milliseconds

val TRANSIENT_GATE_DURATION = 500.milliseconds
val LONG_PRESS_ADDED_DURATION = 500.milliseconds
val ACTION_UP_DURATION = 250.milliseconds

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class ChargingStateGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class DeviceNotInteractiveGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class KeyguardProximityGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class KeyguardShowingGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class PowerSaveModeGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class ProximityNearGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class QuickTapDisabledGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class ScreenTouchGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class SilenceAlertsDisabledGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class SystemKeyPressGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class TelephonyOffHookGate

@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class UsbStateChangeGate

@Module
abstract class GateModule {
    companion object {
        const val LONG_PRESS_ADDED_DURATION_MS = "columbus_long_press_added_duration"
        const val ACTION_UP_DURATION_MS = "columbus_action_up_duration"

        @Provides
        @JvmStatic
        @Named(TRANSIENT_GATE_DURATION_MS)
        fun provideTransientGateDuration(): Long = TRANSIENT_GATE_DURATION.inWholeMilliseconds

        @Provides
        @JvmStatic
        @Named(LONG_PRESS_ADDED_DURATION_MS)
        fun provideLongPressAddedDuration(): Long = LONG_PRESS_ADDED_DURATION.inWholeMilliseconds

        @Provides
        @JvmStatic
        @Named(ACTION_UP_DURATION_MS)
        fun provideActionUpDuration(): Long = ACTION_UP_DURATION.inWholeMilliseconds

        @Provides
        @JvmStatic
        @Named(BLOCKING_SYSTEM_KEYS)
        @ElementsIntoSet
        fun provideBlockingKeys(): Set<Int> =
            setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_POWER)

        @Provides
        @JvmStatic
        @Named(QUICK_TAP_INPUT_MONITOR)
        fun provideInputMonitor(context: Context): InputMonitorCompat =
            InputMonitorCompat("Quick Tap", Display.DEFAULT_DISPLAY, context)

        @Provides
        @JvmStatic
        fun provideGateState(): DefaultStatefulDelegate<Gate.State> =
            DefaultStatefulDelegate(Gate.State.Open())

        @Provides
        @JvmStatic
        @ChargingStateGate
        fun provideChargingStateGate(
            flowGate: Lazy<ChargingState>,
            legacyGate: Lazy<LegacyChargingState>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @DeviceNotInteractiveGate
        fun provideDeviceNotInteractiveGate(
            flowGate: Lazy<DeviceNotInteractive>,
            legacyGate: Lazy<PowerState>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @KeyguardProximityGate
        fun provideKeyguardProximityGate(
            flowGate: Lazy<KeyguardProximity>,
            legacyGate: Lazy<LegacyKeyguardProximity>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @KeyguardShowingGate
        fun provideKeyguardShowingGate(
            flowGate: Lazy<KeyguardShowing>,
            legacyGate: Lazy<KeyguardVisibility>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @PowerSaveModeGate
        fun providePowerSaveModeGate(
            flowGate: Lazy<PowerSaveMode>,
            legacyGate: Lazy<PowerSaveState>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @ProximityNearGate
        fun provideProximityNearGate(
            flowGate: Lazy<ProximityNear>,
            legacyGate: Lazy<Proximity>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @QuickTapDisabledGate
        fun provideQuickTapDisabledGate(
            flowGate: Lazy<QuickTapDisabled>,
            legacyGate: Lazy<FlagEnabled>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @ScreenTouchGate
        fun provideScreenTouchGate(
            flowGate: Lazy<ScreenTouch>,
            legacyGate: Lazy<LegacyScreenTouch>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @SilenceAlertsDisabledGate
        fun provideSilenceAlertsDisabledGate(
            flowGate: Lazy<SilenceAlertsDisabled>,
            legacyGate: Lazy<LegacySilenceAlertsDisabled>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @SystemKeyPressGate
        fun provideSystemKeyPressGate(
            flowGate: Lazy<SystemKeyPress>,
            legacyGate: Lazy<LegacySystemKeyPress>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @TelephonyOffHookGate
        fun provideTelephonyOffHookGate(
            flowGate: Lazy<TelephonyOffHook>,
            legacyGate: Lazy<TelephonyActivity>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        @Provides
        @JvmStatic
        @UsbStateChangeGate
        fun provideUsbStateChangeGate(
            flowGate: Lazy<UsbStateChange>,
            legacyGate: Lazy<UsbState>,
        ): GateCompat = selectGate(flowGate, legacyGate)

        // ??? Stock chooses between the flow based gate and its legacy counterpart here. R8
        // folded the condition to "legacy" in CP2A (the flow gate's Lazy is created but never
        // read), so the original check is unknown; QUICK_TAP_FLOW_FRAMEWORK is the likely one.
        private fun selectGate(
            flowGate: Lazy<out GateCompat>,
            legacyGate: Lazy<out GateCompat>,
        ): GateCompat = legacyGate.get()
    }
}
