/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power

import android.app.NotificationManager
import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

// ??? R8 stripped every member and no consumer survives; the component still builds a singleton
// provider for it next to the PowerNotificationWarningsGoogleImpl dependencies.
@SysUISingleton
class InsufficientChargerNotification
@Inject
constructor(
    @Application context: Context,
    @Application applicationScope: CoroutineScope,
    notificationManager: NotificationManager,
)
