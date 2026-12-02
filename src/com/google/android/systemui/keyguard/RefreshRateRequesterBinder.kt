/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard

import android.content.res.Resources
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.google.android.systemui.keyguard.domain.interactor.RefreshRateInteractor
import com.google.android.systemui.res.R
import dagger.Lazy
import java.io.PrintWriter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Requests the max refresh rate while UDFPS authentication is possible on keyguard. */
@SysUISingleton
class RefreshRateRequesterBinder
@Inject
constructor(
    @Main private val resources: Resources,
    private val interactor: Lazy<RefreshRateInteractor>,
    @Application private val scope: CoroutineScope,
) : CoreStartable {

    private val enabled: Boolean
        get() = resources.getBoolean(R.bool.config_request_pre_auth_refresh_rate)

    override fun start() {
        if (enabled) {
            scope.launch {
                interactor.get().requestOverridingMaxRefreshRate.collect {
                    interactor.get().requestMaxRefreshRate(it)
                }
            }
        }
    }

    override fun dump(pw: PrintWriter, args: Array<out String>) {
        pw.println("enabled: $enabled")
    }
}
