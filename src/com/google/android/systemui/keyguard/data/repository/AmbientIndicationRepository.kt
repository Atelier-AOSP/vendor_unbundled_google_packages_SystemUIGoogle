/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.repository

import com.android.systemui.dagger.SysUISingleton
import com.google.android.systemui.keyguard.shared.AmbientIndicationMusic
import com.google.android.systemui.keyguard.shared.AmbientIndicationMusicStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow

@SysUISingleton
class AmbientIndicationRepository @Inject constructor() {
    val ambientMusic = MutableStateFlow<AmbientIndicationMusic?>(null)
    val reverseChargingMessage = MutableStateFlow("")
    val wirelessChargingMessage = MutableStateFlow("")
    val ambientMusicStatus = MutableStateFlow(AmbientIndicationMusicStatus(false, false))
}
