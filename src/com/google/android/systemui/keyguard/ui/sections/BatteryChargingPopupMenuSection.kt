/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.sections

import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.shared.model.KeyguardSection
import javax.inject.Inject

/** Legacy blueprint section of the lock screen Extreme Charging button. */
// ??? Stock keeps no members: the legacy blueprint path is compiled out, so R8 stripped the view
// methods along with their bodies. The Compose path is BatteryChargingElementProvider.
@SysUISingleton
class BatteryChargingPopupMenuSection @Inject constructor() : KeyguardSection() {
    override fun addViews(constraintLayout: ConstraintLayout) {}

    override fun bindData(constraintLayout: ConstraintLayout) {}

    override fun applyConstraints(constraintSet: ConstraintSet) {}

    override fun removeViews(constraintLayout: ConstraintLayout) {}
}
