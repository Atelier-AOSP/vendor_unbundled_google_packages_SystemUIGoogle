/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import android.os.UserHandle
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.google.android.systemui.keyguard.data.repository.BlueflaxQuickAffordanceRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.map

@SysUISingleton
class BlueflaxQuickAffordanceInteractor
@Inject
constructor(
    private val repository: BlueflaxQuickAffordanceRepository,
    val selectedUserInteractor: SelectedUserInteractor,
) {
    val isCurrentUserSystem =
        selectedUserInteractor.selectedUser.map { it == UserHandle.USER_SYSTEM }
    val isFlagEnabled = repository.isFlagEnabled
    val affordanceState = repository.affordanceState
    val isPackageAvailable = repository.isPackageAvailable
    val dynamicResources = repository.dynamicResources

    fun toggleAmbientAudioCapture() {
        repository.toggleAmbientAudioCapture()
    }
}
