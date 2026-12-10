/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.repository

import com.android.systemui.common.shared.model.Icon

/** Blueflax affordance label and icons, loaded from the Blueflax app's resources. */
data class BlueflaxDynamicResources(
    val pickerLabel: String,
    val idleIcon: Icon.Loaded,
    val activeIcon: Icon.Loaded,
)
