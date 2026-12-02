/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.content.Context;
import android.content.res.Resources;
import android.os.PowerManager;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;

import com.google.android.systemui.elmyra.actions.Action;
import com.google.android.systemui.elmyra.actions.CameraAction;
import com.google.android.systemui.elmyra.actions.DismissTimer;
import com.google.android.systemui.elmyra.actions.LaunchOpa;
import com.google.android.systemui.elmyra.actions.SetupWizardAction;
import com.google.android.systemui.elmyra.actions.SilenceCall;
import com.google.android.systemui.elmyra.actions.SnoozeAlarm;
import com.google.android.systemui.elmyra.actions.UnpinNotifications;
import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.feedback.HapticClick;
import com.google.android.systemui.elmyra.feedback.NavUndimEffect;
import com.google.android.systemui.elmyra.feedback.SquishyNavigationButtons;
import com.google.android.systemui.elmyra.feedback.UserActivity;
import com.google.android.systemui.elmyra.gates.CameraVisibility;
import com.google.android.systemui.elmyra.gates.ChargingState;
import com.google.android.systemui.elmyra.gates.Gate;
import com.google.android.systemui.elmyra.gates.KeyguardDeferredSetup;
import com.google.android.systemui.elmyra.gates.LockTask;
import com.google.android.systemui.elmyra.gates.NavigationBarVisibility;
import com.google.android.systemui.elmyra.gates.PowerSaveState;
import com.google.android.systemui.elmyra.gates.SetupWizard;
import com.google.android.systemui.elmyra.gates.SystemKeyPress;
import com.google.android.systemui.elmyra.gates.TelephonyActivity;
import com.google.android.systemui.elmyra.gates.UsbState;
import com.google.android.systemui.elmyra.gates.WakeMode;
import com.google.android.systemui.elmyra.sensors.CHREGestureSensor;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.elmyra.sensors.JNIGestureSensor;
import com.google.android.systemui.elmyra.sensors.config.ScreenStateAdjustment;
import com.google.android.systemui.res.R;

import dagger.Binds;
import dagger.Lazy;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import dagger.multibindings.IntoSet;

import java.util.Set;

import javax.inject.Named;

/**
 * Bindings for Elmyra (Active Edge). The set contributions follow the stock component order. The
 * qualifier names and method names are reconstructed: R8 inlined every binding except {@link
 * #providesGestureSensor}.
 */
@Module
public abstract class ElmyraModule {
    /** Actions that work full screen and on the keyguard: alarms, timers and calls. */
    public static final String FULL_SCREEN_ACTIONS = "elmyra_full_screen_actions";

    public static final String CHARGING_GATE_DURATION = "elmyra_charging_gate_duration";
    public static final String USB_GATE_DURATION = "elmyra_usb_gate_duration";
    public static final String SYSTEM_KEY_GATE_DURATION = "elmyra_system_key_gate_duration";

    @Provides
    @SysUISingleton
    static GestureSensor providesGestureSensor(
            Context context,
            Lazy<JNIGestureSensor> jniGestureSensor,
            Lazy<CHREGestureSensor> chreGestureSensor) {
        return JNIGestureSensor.isAvailable(context)
                ? jniGestureSensor.get()
                : chreGestureSensor.get();
    }

    @Provides
    @IntoSet
    static ScreenStateAdjustment provideScreenStateAdjustment(
            Context context,
            PowerManager powerManager,
            KeyguardUpdateMonitor keyguardUpdateMonitor) {
        return new ScreenStateAdjustment(context, powerManager, keyguardUpdateMonitor);
    }

    @Provides
    @Named(CHARGING_GATE_DURATION)
    static int provideChargingGateDuration(@Main Resources resources) {
        return resources.getInteger(R.integer.elmyra_charging_gate_duration);
    }

    @Provides
    @Named(USB_GATE_DURATION)
    static int provideUsbGateDuration(@Main Resources resources) {
        return resources.getInteger(R.integer.elmyra_usb_gate_duration);
    }

    @Provides
    @Named(SYSTEM_KEY_GATE_DURATION)
    static int provideSystemKeyGateDuration(@Main Resources resources) {
        return resources.getInteger(R.integer.elmyra_system_key_gate_duration);
    }

    // Full screen actions

    @Binds
    @IntoSet
    @Named(FULL_SCREEN_ACTIONS)
    abstract Action bindDismissTimer(DismissTimer dismissTimer);

    @Binds
    @IntoSet
    @Named(FULL_SCREEN_ACTIONS)
    abstract Action bindSnoozeAlarm(SnoozeAlarm snoozeAlarm);

    @Binds
    @IntoSet
    @Named(FULL_SCREEN_ACTIONS)
    abstract Action bindSilenceCall(SilenceCall silenceCall);

    // Actions

    @Provides
    @ElementsIntoSet
    static Set<Action> provideFullScreenActions(
            @Named(FULL_SCREEN_ACTIONS) Set<Action> fullScreenActions) {
        return fullScreenActions;
    }

    @Binds
    @IntoSet
    abstract Action bindUnpinNotifications(UnpinNotifications unpinNotifications);

    @Binds
    @IntoSet
    abstract Action bindCameraAction(CameraAction cameraAction);

    @Binds
    @IntoSet
    abstract Action bindSetupWizardAction(SetupWizardAction setupWizardAction);

    @Binds
    @IntoSet
    abstract Action bindLaunchOpa(LaunchOpa launchOpa);

    // Feedback effects

    @Binds
    @IntoSet
    abstract FeedbackEffect bindHapticClick(HapticClick hapticClick);

    @Binds
    @IntoSet
    abstract FeedbackEffect bindSquishyNavigationButtons(
            SquishyNavigationButtons squishyNavigationButtons);

    @Binds
    @IntoSet
    abstract FeedbackEffect bindNavUndimEffect(NavUndimEffect navUndimEffect);

    @Binds
    @IntoSet
    abstract FeedbackEffect bindUserActivity(UserActivity userActivity);

    // Gates

    @Provides
    @IntoSet
    static Gate provideKeyguardDeferredSetup(
            KeyguardDeferredSetup.Factory factory,
            @Named(FULL_SCREEN_ACTIONS) Set<Action> fullScreenActions) {
        return factory.create(fullScreenActions);
    }

    @Binds
    @IntoSet
    abstract Gate bindWakeMode(WakeMode wakeMode);

    @Binds
    @IntoSet
    abstract Gate bindCameraVisibility(CameraVisibility cameraVisibility);

    @Binds
    @IntoSet
    abstract Gate bindChargingState(ChargingState chargingState);

    @Binds
    @IntoSet
    abstract Gate bindUsbState(UsbState usbState);

    @Binds
    @IntoSet
    abstract Gate bindNavigationBarVisibility(NavigationBarVisibility navigationBarVisibility);

    @Binds
    @IntoSet
    abstract Gate bindTelephonyActivity(TelephonyActivity telephonyActivity);

    @Binds
    @IntoSet
    abstract Gate bindSetupWizard(SetupWizard setupWizard);

    @Binds
    @IntoSet
    abstract Gate bindSystemKeyPress(SystemKeyPress systemKeyPress);

    @Binds
    @IntoSet
    abstract Gate bindPowerSaveState(PowerSaveState powerSaveState);

    @Binds
    @IntoSet
    abstract Gate bindLockTask(LockTask lockTask);
}
