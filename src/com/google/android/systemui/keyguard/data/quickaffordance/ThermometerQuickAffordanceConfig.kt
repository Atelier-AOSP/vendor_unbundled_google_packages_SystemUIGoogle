/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.quickaffordance

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig
import com.android.systemui.settings.UserTracker
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Lock screen shortcut to the Pixel Thermometer app.
 *
 * Stock gates it behind a feature flag that is off, so only the flag-off path is kept: the shortcut
 * is always hidden and unavailable in the picker.
 */
@SysUISingleton
class ThermometerQuickAffordanceConfig
@Inject
constructor(
    @Application private val context: Context,
    private val activityIntentHelper: ActivityIntentHelper,
    private val userTracker: UserTracker,
) : KeyguardQuickAffordanceConfig {

    private val thermometerMainActivityIntent =
        Intent.makeMainActivity(ComponentName(THERMOMETER_PACKAGE, THERMOMETER_ACTIVITY))

    override val key: String = "thermometer"

    override val pickerIconResourceId: Int = R.drawable.ic_thermometer_lockscreen

    override val lockScreenState: Flow<KeyguardQuickAffordanceConfig.LockScreenState>
        get() = flow {
            Log.i(TAG, "Thermometer hidden on lockscreen: flag not enabled")
            emit(KeyguardQuickAffordanceConfig.LockScreenState.Hidden)
        }

    override fun pickerName(): String = context.getString(R.string.thermometer_label)

    override suspend fun getPickerScreenState(): KeyguardQuickAffordanceConfig.PickerScreenState {
        Log.i(TAG, "Thermometer unavailable in picker: flag not enabled")
        return KeyguardQuickAffordanceConfig.PickerScreenState.UnavailableOnDevice
    }

    override fun onTriggered(
        expandable: Expandable?
    ): KeyguardQuickAffordanceConfig.OnTriggeredResult =
        KeyguardQuickAffordanceConfig.OnTriggeredResult.StartActivity(
            thermometerMainActivityIntent,
            canShowWhileLocked = false,
        )

    /** Unused, as only the flag-off path remains. */
    fun isThermometerAvailable(): Boolean =
        activityIntentHelper.getTargetActivityInfo(
            thermometerMainActivityIntent,
            userTracker.userId,
            /* onlyDirectBootAware= */ false,
        ) != null && context.packageManager.hasSystemFeature(FEATURE_THERMOMETER)

    private companion object {
        const val TAG = "ThermometerQuickAffordanceConfig"
        const val THERMOMETER_PACKAGE = "com.google.android.apps.pixel.health"
        const val THERMOMETER_ACTIVITY =
            "com.google.android.apps.pixel.health.thermometer.ThermometerHomeActivity"
        const val FEATURE_THERMOMETER = "com.google.android.feature.FIR.PROXIMITY"
    }
}
