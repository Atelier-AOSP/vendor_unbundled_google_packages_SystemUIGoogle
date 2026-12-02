/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.binder

import android.content.pm.PackageManager
import android.widget.FrameLayout
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.ui.view.LowLightLottieView
import com.android.systemui.shade.ShadeViewProviderModule.Companion.LOW_LIGHT_CONTAINER
import com.android.systemui.statusbar.NotificationShadeWindowController
import com.android.systemui.util.settings.SystemSettings
import com.google.android.systemui.keyguard.domain.interactor.LowLightFaceInteractor
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * The low light face unlock animation. Its start() is empty in CP2A, where the feature is off; the
 * dependencies are kept as in the stock graph.
 */
@SysUISingleton
class LowLightFaceAnimationBinder
@Inject
constructor(
    @Application private val applicationScope: CoroutineScope,
    @Background private val bgDispatcher: CoroutineDispatcher,
    // Stock injects SystemSettingsImpl, which r1 keeps package-private.
    private val systemSettings: SystemSettings,
    private val packageManager: PackageManager,
    private val interactor: LowLightFaceInteractor,
    private val lowLightLottieView: LowLightLottieView,
    @Named(LOW_LIGHT_CONTAINER) private val lowLightAnimationContainer: FrameLayout,
    private val notificationShadeWindowController: NotificationShadeWindowController,
) : CoreStartable {
    override fun start() {}
}
