/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.google.android.energyeffects.colors.EnergyColors

/**
 * The summarization icon: a spark and two lines, each filled with the energy gradient of the
 * primary color through an offscreen layer.
 */
abstract class BaseSummarizationDrawable(context: Context) : Drawable() {
    private val primaryColor = context.getColor(com.android.internal.R.color.materialColorPrimary)
    private val energyColors =
        EnergyColors.of(com.android.internal.R.color.materialColorPrimary, context)

    protected val sparkPaint =
        Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }
    protected val linesPaint =
        Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }

    private var sparkBitmap: Bitmap? = null
    private var sparkCanvas: Canvas? = null
    private var linesBitmap: Bitmap? = null
    private var linesCanvas: Canvas? = null

    abstract val sparkIcon: Drawable
    abstract val linesIcon: Drawable

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val width = bounds.width()
        val height = bounds.height()
        sparkIcon.bounds = bounds
        linesIcon.bounds = bounds
        updateGradients(width, height)
        createLayers(width, height)
    }

    private fun updateGradients(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val colors = intArrayOf(primaryColor, energyColors.mid, energyColors.end)
        val w = width.toFloat()
        val h = height.toFloat()
        sparkPaint.shader =
            LinearGradient(
                w * 0.25f,
                h * 0.25f,
                w * 0.75f,
                h * 0.75f,
                colors,
                null,
                Shader.TileMode.CLAMP,
            )
        linesPaint.shader = LinearGradient(0f, 0f, w, 0f, colors, null, Shader.TileMode.CLAMP)
    }

    private fun createLayers(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        sparkBitmap?.recycle()
        linesBitmap?.recycle()
        sparkBitmap =
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                sparkCanvas = Canvas(it)
            }
        linesBitmap =
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                linesCanvas = Canvas(it)
            }
    }

    /** Redraws both icons into their layers and fills them with the gradients. */
    protected fun preRenderLayers() {
        val width = bounds.width()
        val height = bounds.height()
        if (width <= 0 || height <= 0) return
        val sparkCanvas = sparkCanvas ?: return
        val linesCanvas = linesCanvas ?: return
        val sparkBitmap = sparkBitmap ?: return
        val linesBitmap = linesBitmap ?: return
        val sparkBounds = Rect(sparkIcon.bounds)
        val linesBounds = Rect(linesIcon.bounds)
        sparkIcon.setBounds(0, 0, width, height)
        linesIcon.setBounds(0, 0, width, height)
        val w = width.toFloat()
        val h = height.toFloat()
        sparkBitmap.eraseColor(Color.TRANSPARENT)
        sparkIcon.draw(sparkCanvas)
        sparkCanvas.drawRect(0f, 0f, w, h, sparkPaint)
        linesBitmap.eraseColor(Color.TRANSPARENT)
        linesIcon.draw(linesCanvas)
        linesCanvas.drawRect(0f, 0f, w, h, linesPaint)
        sparkIcon.bounds = sparkBounds
        linesIcon.bounds = linesBounds
    }

    protected fun drawLayers(canvas: Canvas) {
        val sparkBitmap = sparkBitmap ?: return
        val linesBitmap = linesBitmap ?: return
        canvas.drawBitmap(sparkBitmap, 0f, 0f, null)
        canvas.drawBitmap(linesBitmap, 0f, 0f, null)
    }

    override fun setAlpha(alpha: Int) {
        sparkPaint.alpha = alpha
        linesPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getColorFilter(): ColorFilter? = null

    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    // The gradients replace any tint.
    override fun setTint(tintColor: Int) {}

    override fun setTintList(tint: ColorStateList?) {}

    override fun setTintMode(tintMode: PorterDuff.Mode?) {}
}
