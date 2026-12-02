/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy

import android.content.Context
import android.os.PowerManager
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class PowerManagerWrapper @Inject constructor(context: Context) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager?

    fun newWakeLock(levelAndFlags: Int, tag: String): WakeLockWrapper =
        WakeLockWrapper(powerManager?.newWakeLock(levelAndFlags, tag))

    fun isInteractive(): Boolean? = powerManager?.isInteractive

    class WakeLockWrapper(private val wakeLock: PowerManager.WakeLock?) {
        fun acquire(timeout: Long) {
            wakeLock?.acquire(timeout)
        }
    }
}
