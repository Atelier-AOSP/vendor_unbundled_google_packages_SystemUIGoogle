/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.graphics.withTranslation
import com.google.android.systemui.res.R

/** The summarization icon in its end state, for notifications whose animation already played. */
class StaticSummarizationDrawable(context: Context) : BaseSummarizationDrawable(context) {
    override val sparkIcon: Drawable =
        context.getDrawable(R.drawable.ai_summary_spark_end)!!.mutate()
    override val linesIcon: Drawable =
        context.getDrawable(R.drawable.ai_summary_lines_end)!!.mutate()

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        preRenderLayers()
        canvas.withTranslation(bounds.left.toFloat(), bounds.top.toFloat()) { drawLayers(this) }
    }

    override fun getIntrinsicWidth(): Int = sparkIcon.intrinsicWidth

    override fun getIntrinsicHeight(): Int = sparkIcon.intrinsicHeight
}
