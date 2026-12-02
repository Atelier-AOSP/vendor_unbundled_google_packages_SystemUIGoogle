/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints

import android.os.Handler
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import javax.inject.Inject

/**
 * Hides the navigation bar while either SystemUI or the assistant asks for it, and shows it again
 * after a timeout.
 */
@SysUISingleton
class NavBarFadeController
@Inject
constructor(private val navBarFader: NavBarFader, @Main private val handler: Handler) :
    NgaMessageHandler.NavBarVisibilityListener {
    private val onTimeout =
        object : Runnable {
            override fun run() {
                systemVisible = true
                ngaVisible = true
                update()
            }
        }
    private var systemVisible = true
    private var ngaVisible = true

    override fun onVisibleRequest(visible: Boolean) {
        ngaVisible = visible
        update()
    }

    fun onSystemVisibilityChanged(visible: Boolean) {
        systemVisible = visible
        update()
    }

    private fun update() {
        val visible = systemVisible && ngaVisible
        handler.removeCallbacks(onTimeout)
        if (!visible) {
            handler.postDelayed(onTimeout, TIMEOUT_MS)
        }
        navBarFader.onVisibilityChanged(visible)
    }

    private companion object {
        const val TIMEOUT_MS = 10000L
    }
}
