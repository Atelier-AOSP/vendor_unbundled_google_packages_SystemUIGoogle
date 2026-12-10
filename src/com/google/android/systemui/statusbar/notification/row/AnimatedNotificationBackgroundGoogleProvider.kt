/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row

import android.content.Context
import com.android.systemui.statusbar.notification.row.AnimatedNotificationBackground
import com.android.systemui.statusbar.notification.row.AnimatedNotificationBackgroundProvider
import com.android.systemui.util.animation.data.repository.AnimationStatusRepository
import com.android.systemui.util.time.SystemClock
import javax.inject.Inject

class AnimatedNotificationBackgroundGoogleProvider
@Inject
constructor(
    private val animationStatusRepository: AnimationStatusRepository,
    private val clock: SystemClock,
) : AnimatedNotificationBackgroundProvider {

    override fun get(sysUiContext: Context): AnimatedNotificationBackground =
        AnimatedNotificationBackgroundGoogle(sysUiContext, animationStatusRepository, clock)
}
