/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.setup

import com.android.systemui.CoreStartable
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class SetupWizardStartable
@Inject
constructor(broadcastDispatcher: BroadcastDispatcher, setupReceiver: SetupReceiver) :
    CoreStartable {
    // ??? Stock start() is empty and SetupReceiver is never registered: R8 removed the
    // registration, likely behind a flag that is off. Stock still injects both dependencies.
    override fun start() {}
}
