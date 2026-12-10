/*
 * SPDX-FileCopyrightText: 2020 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.dagger;

import android.app.Service;
import android.content.BroadcastReceiver;

import com.android.systemui.CoreStartable;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.power.EnhancedEstimates;
import com.android.systemui.power.PowerUI;
import com.android.systemui.power.data.repository.PowerRepositoryModule;
import com.android.systemui.power.domain.interactor.ControlScreenOffInteractor;
import com.android.systemui.power.domain.interactor.PowerInteractor;
import com.android.systemui.statusbar.policy.ConfigurationController;

import com.google.android.systemui.power.EnhancedEstimatesGoogleImpl;
import com.google.android.systemui.power.PowerNotificationWarningsGoogleImpl;
import com.google.android.systemui.power.batterycharging.dagger.BatteryChargingInternalModule;
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractor;
import com.google.android.systemui.power.batterycharging.domain.interactor.BatteryChargingInteractorImpl;
import com.google.android.systemui.power.batteryevent.common.dagger.EventFrameworkModule;
import com.google.android.systemui.power.batteryevent.repository.GoogleBatteryManagerWrapperImpl;
import com.google.android.systemui.power.batteryhealth.HealthService;
import com.google.android.systemui.power.batteryhealth.HealthUpdateReceiver;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.IntoSet;

/** Dagger Module for code in the power package. */
@Module(
        includes = {
            BatteryChargingInternalModule.class,
            EventFrameworkModule.class,
            PowerRepositoryModule.class,
        })
public interface PowerModuleGoogle {
    /** Starts PowerUI. */
    @Binds
    @IntoMap
    @ClassKey(PowerUI.class)
    CoreStartable bindPowerUIStartable(PowerUI impl);

    @Binds
    @IntoMap
    @ClassKey(PowerInteractor.class)
    CoreStartable bindPowerInteractor(PowerInteractor impl);

    @Binds
    @IntoMap
    @ClassKey(ControlScreenOffInteractor.class)
    CoreStartable bindControlScreenOffInteractorStartable(ControlScreenOffInteractor impl);

    /** Listen to config changes for PowerUI. */
    @Binds
    @IntoSet
    ConfigurationController.ConfigurationListener bindPowerUIConfigChanges(PowerUI impl);

    /** Binds EnhancedEstimates to EnhancedEstimatesGoogleImpl. */
    @Binds
    EnhancedEstimates bindEnhancedEstimates(EnhancedEstimatesGoogleImpl enhancedEstimates);

    /** Binds WarningsUI to PowerNotificationWarningsGoogleImpl. */
    @Binds
    PowerUI.WarningsUI provideWarningsUi(PowerNotificationWarningsGoogleImpl controllerImpl);

    /** Binds BatteryChargingInteractor. */
    @Binds
    BatteryChargingInteractor bindBatteryChargingInteractor(BatteryChargingInteractorImpl impl);

    /** Injects HealthService. */
    @Binds
    @IntoMap
    @ClassKey(HealthService.class)
    Service bindHealthService(HealthService service);

    /** Injects HealthUpdateReceiver. */
    @Binds
    @IntoMap
    @ClassKey(HealthUpdateReceiver.class)
    BroadcastReceiver bindHealthUpdateReceiver(HealthUpdateReceiver receiver);

    /** Provides the GoogleBatteryManager wrapper shared by the battery HAL clients. */
    @Provides
    @SysUISingleton
    static GoogleBatteryManagerWrapperImpl provideGoogleBatteryManagerWrapper() {
        return new GoogleBatteryManagerWrapperImpl();
    }
}
