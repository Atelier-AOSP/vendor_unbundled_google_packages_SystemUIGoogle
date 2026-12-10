/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Rect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.os.Trace
import android.view.View
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.withTranslation
import com.android.systemui.blur.RenderEffect
import com.android.systemui.statusbar.notification.row.ImageSpanHandlingDrawable
import com.android.systemui.util.ListenerSet
import com.google.android.systemui.res.R
import java.util.WeakHashMap

/** The summarization icon with its draw-in animation and a glow behind the spark. */
class AnimatedSummarizationDrawable(context: Context) :
    BaseSummarizationDrawable(context), Animatable2, ImageSpanHandlingDrawable {

    private val drawableCallback =
        object : Drawable.Callback {
            override fun invalidateDrawable(who: Drawable) {
                invalidateSelf()
            }

            override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                scheduleSelf(what, `when`)
            }

            override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                unscheduleSelf(what)
            }
        }

    override val sparkIcon: AnimatedVectorDrawable =
        (context.getDrawable(R.drawable.ai_summary_spark_animated)!!.mutate()
                as AnimatedVectorDrawable)
            .apply {
                callback = drawableCallback
                registerAnimationCallback(
                    object : Animatable2.AnimationCallback() {
                        override fun onAnimationStart(drawable: Drawable) {
                            if (!isTraceStarted) {
                                isTraceStarted = true
                                Trace.beginAsyncSection(
                                    TRACE_ANIMATION,
                                    this@AnimatedSummarizationDrawable.hashCode(),
                                )
                            }
                            glowAnimator.start()
                        }
                    }
                )
            }

    override val linesIcon: AnimatedVectorDrawable =
        (context.getDrawable(R.drawable.ai_summary_lines_animated)!!.mutate()
                as AnimatedVectorDrawable)
            .apply { callback = drawableCallback }

    private var callbacks = ListenerSet<Animatable2.AnimationCallback>()
    private val viewsToInvalidate = WeakHashMap<View, Any>()
    private val blurRenderNode = RenderNode("SummarizationGlowNode")

    @VisibleForTesting
    val glowAnimator =
        SummarizationGlowAnimator(
            context,
            sparkIcon.intrinsicWidth,
            onUpdate = { blurRadius, alpha, exposure ->
                updateGlowBlur(blurRadius)
                glowAlpha = alpha
                blurRenderNode.alpha = alpha
                invalidateSelf()
                updatePaintExposure(exposure)
            },
            onAnimationStart = {
                glowAlpha = 0f
                blurRenderNode.alpha = 0f
            },
            onAnimationEnd = {
                glowAlpha = 0f
                blurRenderNode.alpha = 0f
                updateGlowBlur(0f)
                updatePaintExposure(0f)
                handleAnimationEnd()
            },
        )

    private val colorMatrix = ColorMatrix()
    private var glowAlpha = 0f
    private var isStarted = false
    private var isTraceStarted = false

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        preRenderLayers()
        if (glowAnimator.isRunning && glowAlpha > VISIBLE_THRESHOLD) {
            drawLayers(blurRenderNode.beginRecording())
            blurRenderNode.endRecording()
            canvas.drawRenderNode(blurRenderNode)
        }
        canvas.withTranslation(bounds.left.toFloat(), bounds.top.toFloat()) { drawLayers(this) }
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        blurRenderNode.setPosition(bounds.left, bounds.top, bounds.right, bounds.bottom)
    }

    override fun getIntrinsicWidth(): Int = sparkIcon.intrinsicWidth

    override fun getIntrinsicHeight(): Int = sparkIcon.intrinsicHeight

    override fun invalidateSelf() {
        super.invalidateSelf()
        val views = synchronized(viewsToInvalidate) { viewsToInvalidate.keys.toTypedArray() }
        for (view in views) {
            view.invalidate()
        }
    }

    override fun addViewToInvalidate(view: View) {
        synchronized(viewsToInvalidate) { viewsToInvalidate[view] = Any() }
    }

    // ??? Nothing calls this in stock, so R8 removed the body; it mirrors addViewToInvalidate.
    override fun removeViewFromInvalidate(view: View) {
        synchronized(viewsToInvalidate) { viewsToInvalidate.remove(view) }
    }

    override fun start() {
        if (isStarted) return
        isStarted = true
        sparkIcon.start()
        linesIcon.start()
        for (callback in callbacks) {
            callback.onAnimationStart(this)
        }
    }

    override fun stop() {
        sparkIcon.stop()
        linesIcon.stop()
        glowAnimator.cancel()
        handleAnimationEnd()
    }

    override fun isRunning(): Boolean =
        sparkIcon.isRunning || linesIcon.isRunning || glowAnimator.isRunning

    override fun registerAnimationCallback(callback: Animatable2.AnimationCallback) {
        callbacks.addIfAbsent(callback)
    }

    override fun unregisterAnimationCallback(callback: Animatable2.AnimationCallback): Boolean =
        callbacks.remove(callback)

    override fun clearAnimationCallbacks() {
        callbacks = ListenerSet()
    }

    private fun handleAnimationEnd() {
        if (!isStarted) return
        isStarted = false
        if (isTraceStarted) {
            isTraceStarted = false
            Trace.endAsyncSection(TRACE_ANIMATION, hashCode())
        }
        for (callback in callbacks) {
            callback.onAnimationEnd(this)
        }
    }

    private fun updateGlowBlur(blurRadius: Float) {
        if (blurRadius > VISIBLE_THRESHOLD) {
            blurRenderNode.setRenderEffect(
                RenderEffect.createBlurEffect(
                    TRACE_GLOW,
                    blurRadius,
                    blurRadius,
                    Shader.TileMode.CLAMP,
                )
            )
        } else {
            RenderEffect.endTracing(TRACE_GLOW)
            blurRenderNode.setRenderEffect(null)
        }
        invalidateSelf()
    }

    /** Brightens both layers towards white by [exposure]. */
    private fun updatePaintExposure(exposure: Float) {
        val colorFilter =
            if (exposure <= VISIBLE_THRESHOLD) {
                null
            } else {
                val scale = 1f - exposure
                val offset = exposure * 255f
                colorMatrix.setScale(scale, scale, scale, 1f)
                colorMatrix.array.apply {
                    this[RED_OFFSET_INDEX] = offset
                    this[GREEN_OFFSET_INDEX] = offset
                    this[BLUE_OFFSET_INDEX] = offset
                }
                ColorMatrixColorFilter(colorMatrix)
            }
        sparkPaint.colorFilter = colorFilter
        linesPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    companion object {
        private const val TRACE_ANIMATION = "AnimatedSummarizationDrawable#animation"
        private const val TRACE_GLOW = "AnimatedSummarizationDrawable#glow"

        private const val VISIBLE_THRESHOLD = 0.01f

        // Translation entries of the 4x5 color matrix.
        private const val RED_OFFSET_INDEX = 4
        private const val GREEN_OFFSET_INDEX = 9
        private const val BLUE_OFFSET_INDEX = 14
    }
}
