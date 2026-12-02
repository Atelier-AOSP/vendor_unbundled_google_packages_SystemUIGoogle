/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batterycharging.domain.interactor

import javax.inject.Inject

/** The [BatteryChargingInteractor] bound in CP2A; all its flows emit false. */
// ??? Stock initializes four flowOf(false) members here that R8 stripped along with the
// interface's, so their names are not recoverable.
class NoOpBatteryChargingInteractor @Inject constructor() : BatteryChargingInteractor
