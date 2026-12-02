/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.complication

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/** Hosts the dream weather view and reports taps on it without consuming them. */
class DreamWeatherComplicationContainerView
@JvmOverloads
constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr, defStyleRes) {

    var interceptedOnClickListener: View.OnClickListener? = null

    private val gestureListener =
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                interceptedOnClickListener?.onClick(this@DreamWeatherComplicationContainerView)
                return true
            }
        }

    private val gestureDetector = GestureDetector(context, gestureListener)

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        ev?.let { gestureDetector.onTouchEvent(it) }
        if (interceptedOnClickListener == null) {
            return super.onInterceptTouchEvent(ev)
        }
        return false
    }
}
