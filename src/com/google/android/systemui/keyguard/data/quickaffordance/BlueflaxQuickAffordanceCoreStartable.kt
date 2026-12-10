/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.quickaffordance

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.google.android.systemui.keyguard.data.repository.BlueflaxQuickAffordanceRepository
import com.google.android.systemui.keyguard.shared.flag.BlueflaxQuickAffordanceFlag
import dagger.Lazy
import javax.inject.Inject

@SysUISingleton
class BlueflaxQuickAffordanceCoreStartable
@Inject
constructor(private val repository: Lazy<BlueflaxQuickAffordanceRepository>) : CoreStartable {

    override fun start() {
        if (
            !BlueflaxQuickAffordanceFlag.isForceEnabled() &&
                !BlueflaxQuickAffordanceFlag.isAconfigFlagEnabled()
        ) {
            return
        }
        repository.get().start()
    }
}
