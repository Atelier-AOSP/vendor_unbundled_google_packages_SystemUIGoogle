/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageButton

/** A smartspace page arrow that dims itself while disabled. */
class PaginationArrow
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    ImageButton(context, attrs, defStyleAttr) {

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else DISABLED_ALPHA
    }

    private companion object {
        const val DISABLED_ALPHA = 0.38f
    }
}
