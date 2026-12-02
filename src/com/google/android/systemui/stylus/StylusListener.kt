/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import android.content.Context
import android.hardware.input.InputManager
import android.hardware.input.InputSettings
import android.os.Build
import android.util.Log
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.flags.FeatureFlags
import com.android.systemui.flags.Flags
import com.android.systemui.shared.hardware.hasInternalStylusSource
import com.android.systemui.stylus.StylusManager
import dagger.Lazy
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Offers a system update the first time an internal stylus is used. */
@SysUISingleton
class StylusListener
@Inject
constructor(
    private val context: Context,
    private val inputManager: InputManager,
    private val stylusManager: StylusManager,
    private val featureFlags: FeatureFlags,
    private val lazyNotifier: Lazy<StylusSystemUpdateNotifier>,
    @Application private val coroutineScope: CoroutineScope,
) : CoreStartable {

    private val deviceListener =
        object : StylusManager.StylusCallback {
            override fun onStylusFirstUsed() {
                onRemoteDeviceFound()
                stylusManager.unregisterCallback(this)
            }
        }

    override fun start() {
        if (!featureFlags.isEnabled(Flags.TRACK_STYLUS_EVER_USED)) return

        val isStylusEverUsed = InputSettings.isStylusEverUsed(context)
        if (DEBUG) Log.d(TAG, "Flag value: $isStylusEverUsed.")
        if (isStylusEverUsed) return

        if (!inputManager.hasInternalStylusSource()) {
            if (DEBUG) Log.d(TAG, "Device does not support active styluses.")
            return
        }
        stylusManager.startListener()
        stylusManager.registerCallback(deviceListener)
    }

    private fun onRemoteDeviceFound() {
        coroutineScope.launch { lazyNotifier.get().tryNotifySystemUpdateForStylus() }
    }

    companion object {
        private val TAG = StylusListener::class.simpleName.orEmpty()
        private val DEBUG = Build.IS_DEBUGGABLE
    }
}
