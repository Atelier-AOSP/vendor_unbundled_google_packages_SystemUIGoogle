/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints

import android.animation.ObjectAnimator
import android.view.View
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.navigationbar.NavigationBarController
import javax.inject.Inject
import kotlin.math.abs

/** Fades the navigation bar in and out. */
@SysUISingleton
class NavBarFader
@Inject
constructor(private val navigationBarController: NavigationBarController) {
    private var animator = ObjectAnimator()
    private var targetAlpha = navigationBarController.defaultNavigationBarView?.alpha ?: 1f

    fun onVisibilityChanged(visible: Boolean) {
        val navigationBarView = navigationBarController.defaultNavigationBarView ?: return
        val alpha = if (visible) 1f else 0f
        if (alpha == targetAlpha) return

        animator.cancel()
        val currentAlpha = navigationBarView.alpha
        targetAlpha = alpha
        animator =
            ObjectAnimator.ofFloat(navigationBarView, View.ALPHA, currentAlpha, alpha)
                .setDuration((abs(alpha - currentAlpha) * FADE_DURATION_MS).toLong())
        if (visible) {
            animator.startDelay = FADE_IN_DELAY_MS
        }
        animator.start()
    }

    private companion object {
        const val FADE_DURATION_MS = 80f
        const val FADE_IN_DELAY_MS = 80L
    }
}
