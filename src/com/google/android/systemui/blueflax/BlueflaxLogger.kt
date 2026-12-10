/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.blueflax

import com.android.systemui.log.LogBuffer
import com.android.systemui.log.core.LogLevel
import javax.inject.Inject
import javax.inject.Qualifier

// ??? R8 removed the qualifier; its name is not recoverable.
@Qualifier @MustBeDocumented @Retention(AnnotationRetention.RUNTIME) annotation class BlueflaxLog

class BlueflaxLogger @Inject constructor(@BlueflaxLog private val buffer: LogBuffer) {

    fun d(message: String) {
        buffer.log(TAG, LogLevel.DEBUG, { str1 = message }, { str1 ?: "" })
    }

    private companion object {
        const val TAG = "BlueflaxRepository"
    }
}
