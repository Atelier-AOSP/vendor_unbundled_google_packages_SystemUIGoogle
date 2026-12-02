/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.controls

import android.content.ComponentName
import com.android.systemui.controls.controller.ControlsTileResourceConfiguration
import com.android.systemui.controls.dagger.ControlsComponent
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.res.R as AR
import com.google.android.systemui.res.R
import dagger.Lazy
import javax.inject.Inject

/** Shows the device controls tile as "Home" when Google Home is the preferred provider. */
@SysUISingleton
class GoogleControlsTileResourceConfigurationImpl
@Inject
constructor(private val controlsComponent: Lazy<ControlsComponent>) :
    ControlsTileResourceConfiguration {

    override fun getPackageName(): String? =
        getComponentName().packageName.takeIf { it == GOOGLE_HOME_PACKAGE }

    override fun getTileTitleId(): Int =
        if (getComponentName().packageName == GOOGLE_HOME_PACKAGE) {
            R.string.home_controls_tile_title
        } else {
            AR.string.quick_controls_title
        }

    override fun getTileImageId(): Int =
        if (getComponentName().packageName == GOOGLE_HOME_PACKAGE) {
            R.drawable.home_controls_icon
        } else {
            AR.drawable.controls_icon
        }

    private fun getComponentName(): ComponentName {
        val component = controlsComponent.get()
        if (!component.isEnabled()) return ComponentName("", "")
        return component.getControlsController().get().getPreferredSelection().componentName
    }

    private companion object {
        const val GOOGLE_HOME_PACKAGE = "com.google.android.apps.chromecast.app"
    }
}
