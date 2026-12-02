/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.conditions

import android.content.res.Resources
import com.android.internal.R
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.shared.condition.Condition
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/** Met when the device enables switching to the dock user while docked. */
class TimeoutToDockUserFeatureCondition
@Inject
constructor(@Application scope: CoroutineScope, @Main resources: Resources) : Condition(scope) {

    private val enabled = resources.getBoolean(R.bool.config_enableTimeoutToDockUserWhenDocked)

    // ??? R8 removed the start strategies; Monitor never reads them.
    override val startStrategy: Int = START_EAGERLY

    override suspend fun start() {
        updateCondition(enabled)
    }

    override fun stop() {}
}
