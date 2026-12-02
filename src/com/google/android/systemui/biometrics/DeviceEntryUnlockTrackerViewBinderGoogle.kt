/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.biometrics

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.systemui.biometrics.ui.binder.DeviceEntryUnlockTrackerViewBinder
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.ui.view.KeyguardRootView
import com.android.systemui.lifecycle.repeatWhenAttached
import com.google.android.systemui.biometrics.domain.DeviceEntryUnlockTrackerInteractorGoogle
import javax.inject.Inject
import kotlinx.coroutines.launch

@SysUISingleton
class DeviceEntryUnlockTrackerViewBinderGoogle
@Inject
constructor(private val interactor: DeviceEntryUnlockTrackerInteractorGoogle) :
    DeviceEntryUnlockTrackerViewBinder {

    override fun bind(view: KeyguardRootView) {
        view.repeatWhenAttached {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { interactor.traceDeviceEntryUnlock() }
            }
        }
    }
}
