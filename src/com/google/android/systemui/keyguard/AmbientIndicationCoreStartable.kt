/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard

import android.app.AlarmManager
import android.content.Context
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.google.android.systemui.ambientmusic.AmbientIndicationService
import com.google.android.systemui.keyguard.domain.interactor.AmbientIndicationInteractor
import javax.inject.Inject

@SysUISingleton
class AmbientIndicationCoreStartable
@Inject
constructor(
    private val alarmManager: AlarmManager,
    @Application private val context: Context,
    private val keyguardUpdateMonitor: KeyguardUpdateMonitor,
    private val selectedUserInteractor: SelectedUserInteractor,
    private val ambientIndicationInteractor: AmbientIndicationInteractor,
) : CoreStartable {

    override fun start() {
        AmbientIndicationService(
                alarmManager,
                context,
                keyguardUpdateMonitor,
                selectedUserInteractor,
                ambientIndicationInteractor,
            )
            .start()
    }
}
