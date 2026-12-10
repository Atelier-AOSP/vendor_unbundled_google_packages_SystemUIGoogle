/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.quickaffordance

import android.os.UserHandle
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig
import com.android.systemui.keyguard.shared.quickaffordance.ActivationState
import com.google.android.systemui.keyguard.data.repository.BlueflaxQuickAffordanceRepository
import com.google.android.systemui.keyguard.domain.interactor.BlueflaxQuickAffordanceInteractor
import com.google.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** Lock screen shortcut that toggles Blueflax ambient audio capture. */
@SysUISingleton
class BlueflaxQuickAffordanceConfig
@Inject
constructor(private val interactor: BlueflaxQuickAffordanceInteractor) :
    KeyguardQuickAffordanceConfig {

    override val key: String = "blueflax"

    override fun pickerName(): String {
        if (!isFlagEnabled()) {
            return ""
        }
        return interactor.dynamicResources.value?.pickerLabel ?: ""
    }

    override val pickerIconResourceId: Int = R.drawable.ic_blueflax

    override val lockScreenState: Flow<KeyguardQuickAffordanceConfig.LockScreenState> =
        interactor.isFlagEnabled.flatMapLatest { isFlagEnabled ->
            if (isFlagEnabled) {
                combine(
                    interactor.isCurrentUserSystem,
                    interactor.isPackageAvailable,
                    interactor.affordanceState,
                    interactor.dynamicResources,
                ) { isCurrentUserSystem, isPackageAvailable, affordanceState, dynamicResources ->
                    if (
                        !isCurrentUserSystem ||
                            !isPackageAvailable ||
                            affordanceState ==
                                BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_UNAVAILABLE ||
                            dynamicResources == null
                    ) {
                        KeyguardQuickAffordanceConfig.LockScreenState.Hidden
                    } else if (
                        affordanceState == BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_ACTIVE
                    ) {
                        KeyguardQuickAffordanceConfig.LockScreenState.Visible(
                            dynamicResources.activeIcon,
                            ActivationState.Active,
                        )
                    } else {
                        KeyguardQuickAffordanceConfig.LockScreenState.Visible(
                            dynamicResources.idleIcon,
                            ActivationState.Inactive,
                        )
                    }
                }
            } else {
                flowOf(KeyguardQuickAffordanceConfig.LockScreenState.Hidden)
            }
        }

    override suspend fun getPickerScreenState(): KeyguardQuickAffordanceConfig.PickerScreenState {
        if (
            isFlagEnabled() &&
                interactor.selectedUserInteractor.getSelectedUserId() == UserHandle.USER_SYSTEM &&
                interactor.isPackageAvailable.value &&
                interactor.affordanceState.value !=
                    BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_UNAVAILABLE &&
                interactor.dynamicResources.value != null
        ) {
            return KeyguardQuickAffordanceConfig.PickerScreenState.Default()
        }
        return KeyguardQuickAffordanceConfig.PickerScreenState.UnavailableOnDevice
    }

    override fun onTriggered(
        expandable: Expandable?
    ): KeyguardQuickAffordanceConfig.OnTriggeredResult {
        if (
            isFlagEnabled() &&
                interactor.selectedUserInteractor.getSelectedUserId() == UserHandle.USER_SYSTEM
        ) {
            interactor.toggleAmbientAudioCapture()
        }
        return KeyguardQuickAffordanceConfig.OnTriggeredResult.Handled(false)
    }

    private fun isFlagEnabled(): Boolean = interactor.isFlagEnabled.value
}
