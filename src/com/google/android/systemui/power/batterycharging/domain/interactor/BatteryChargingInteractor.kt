/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.domain.interactor

/** CP2A binds only [NoOpBatteryChargingInteractor], for HealthService. */
// ??? R8 stripped every member: nothing reads them in CP2A. The no-op builds four
// Flow<Boolean> values for them, but their names are not recoverable.
interface BatteryChargingInteractor
