/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.shared.flag

import android.os.SystemProperties
import android.provider.DeviceConfig
import com.android.systemui.util.DeviceConfigProxy

object BlueflaxQuickAffordanceFlag {
    private const val FORCE_ENABLE_PROPERTY = "persist.sys.blueflax.quick_affordance"
    const val DEVICE_CONFIG_DISABLED = "blueflax_quick_affordance_disabled"

    @JvmStatic
    fun isEnabled(deviceConfigProxy: DeviceConfigProxy?): Boolean {
        if (isForceEnabled()) {
            return true
        }
        val disabled =
            runCatching {
                    deviceConfigProxy?.getBoolean(
                        DeviceConfig.NAMESPACE_SYSTEMUI,
                        DEVICE_CONFIG_DISABLED,
                        false,
                    )
                        ?: DeviceConfig.getBoolean(
                            DeviceConfig.NAMESPACE_SYSTEMUI,
                            DEVICE_CONFIG_DISABLED,
                            false,
                        )
                }
                .getOrDefault(false)
        if (disabled) {
            return false
        }
        return isAconfigFlagEnabled()
    }

    fun isForceEnabled(): Boolean = SystemProperties.getBoolean(FORCE_ENABLE_PROPERTY, false)

    // ??? Stock reads an aconfig flag here inside runCatching (false on failure). R8 folded the
    // read to true, so the flag's name is not recoverable.
    fun isAconfigFlagEnabled(): Boolean = runCatching { true }.getOrDefault(false)
}
