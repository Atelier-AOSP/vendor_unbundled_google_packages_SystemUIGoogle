/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.VisibleForTesting
import com.android.app.animation.Interpolators
import com.android.systemui.bcsmartspace.R

/** Smartspace page dots inside a pill that can expand to show previous and next page arrows. */
class PagerDotsWithArrows
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    FrameLayout(context, attrs, defStyleAttr) {

    enum class Direction {
        START,
        END,
    }

    // ??? R8 merged this interface into its only implementation; the name is not recoverable.
    fun interface OnArrowClickListener {
        fun onArrowClick(direction: Direction)
    }

    var numPages = -1
        private set

    var currentPageIndex = -1
        private set

    var arrowsEnabled = false
        set(enabled) {
            if (field == enabled && currentAnimator == null) {
                return
            }
            field = enabled
            currentAnimator?.cancel()
            currentAnimator = null
            if (!ValueAnimator.areAnimatorsEnabled() || !isAttachedToWindow) {
                applyArrowsStateImmediate(enabled)
                return
            }
            if (enabled) {
                animateOpen()
            } else {
                animateClose()
            }
        }

    var onArrowClickListener: OnArrowClickListener? = null

    private var currentAnimator: AnimatorSet? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.pager_dots_with_arrows_container, this, true)
    }

    @VisibleForTesting
    val container: LinearLayout = findViewById(R.id.pager_dots_with_arrows_container)

    @VisibleForTesting val leftArrow: PaginationArrow = findViewById(R.id.left_arrow)

    @VisibleForTesting val rightArrow: PaginationArrow = findViewById(R.id.right_arrow)

    val pagerDots: PagerDots = findViewById(R.id.pager_dots)

    private val savedPaddingTop = paddingTop

    init {
        container.background?.mutate()?.alpha = 0
        leftArrow.setOnClickListener { onArrowClickListener?.onArrowClick(Direction.START) }
        rightArrow.setOnClickListener { onArrowClickListener?.onArrowClick(Direction.END) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        currentAnimator?.cancel()
        currentAnimator = null
        applyArrowsStateImmediate(arrowsEnabled)
    }

    fun setNumPages(pages: Int, isRtl: Boolean) {
        if (pages == numPages) {
            return
        }
        pagerDots.setNumPages(pages, isRtl)
        numPages = pagerDots.numPages
        currentPageIndex = pagerDots.currentPageIndex
        updateArrowStates()
        BcSmartspaceTemplateDataUtils.updateVisibility(this, pagerDots.visibility)
        requestLayout()
        invalidate()
    }

    fun setPageOffset(offset: Float, index: Int) {
        pagerDots.setPageOffset(offset, index)
        currentPageIndex = pagerDots.currentPageIndex
        updateArrowStates()
        invalidate()
    }

    fun setPrimaryColor(color: Int) {
        pagerDots.setPrimaryColor(color)
        leftArrow.setColorFilter(color)
        rightArrow.setColorFilter(color)
        invalidate()
    }

    fun updateArrowStates() {
        if (numPages <= 1) {
            leftArrow.isEnabled = false
            rightArrow.isEnabled = false
        } else {
            leftArrow.isEnabled = currentPageIndex > 0
            rightArrow.isEnabled = currentPageIndex < numPages - 1
        }
    }

    private fun animateOpen() {
        leftArrow.visibility = VISIBLE
        rightArrow.visibility = VISIBLE
        leftArrow.alpha = 1f
        rightArrow.alpha = 1f
        container.background?.mutate()?.alpha = OPAQUE_ALPHA
        val arrowSize =
            context.resources.getDimensionPixelSize(R.dimen.smartspace_pagination_arrow_size)
        val layoutParams = container.layoutParams
        layoutParams.height = arrowSize
        setPaddingRelative(paddingStart, 0, paddingEnd, paddingBottom)
        container.layoutParams = layoutParams
        val pivot = arrowSize / 2f
        container.pivotX = pivot
        container.pivotY = pivot
        // Resume from an interrupted animation instead of jumping back to the start values.
        val startScale = if (container.scaleX in 0.01f..0.99f) container.scaleX else 0.6f
        val startAlpha = if (container.alpha in 0.01f..0.99f) container.alpha else 0f
        val animSet =
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(container, View.SCALE_X, startScale, 1f),
                    ObjectAnimator.ofFloat(container, View.SCALE_Y, startScale, 1f),
                    ObjectAnimator.ofFloat(container, View.ALPHA, startAlpha, 1f),
                )
                duration = OPEN_DURATION_MS
                interpolator = OPEN_INTERPOLATOR
                addListener(
                    object : AnimatorListenerAdapter() {
                        private var cancelled = false

                        override fun onAnimationCancel(animation: Animator) {
                            cancelled = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            if (!cancelled) {
                                currentAnimator = null
                                container.scaleX = 1f
                                container.scaleY = 1f
                                container.alpha = 1f
                            }
                        }
                    }
                )
            }
        currentAnimator = animSet
        animSet.start()
    }

    private fun animateClose() {
        val pivot =
            context.resources.getDimensionPixelSize(R.dimen.smartspace_pagination_arrow_size) / 2f
        container.pivotX = pivot
        container.pivotY = pivot
        val startScale = container.scaleX
        val background = container.background?.mutate()
        val bgAlphaAnim =
            ValueAnimator.ofInt(background?.alpha ?: OPAQUE_ALPHA, 0).apply {
                addUpdateListener(
                    object : ValueAnimator.AnimatorUpdateListener {
                        override fun onAnimationUpdate(animation: ValueAnimator) {
                            background?.alpha = animation.animatedValue as Int
                        }
                    }
                )
            }
        val animSet =
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(container, View.SCALE_X, startScale, 0.7f),
                    ObjectAnimator.ofFloat(container, View.SCALE_Y, startScale, 0.7f),
                    ObjectAnimator.ofFloat(leftArrow, View.ALPHA, leftArrow.alpha, 0f),
                    ObjectAnimator.ofFloat(rightArrow, View.ALPHA, rightArrow.alpha, 0f),
                    bgAlphaAnim,
                )
                duration = CLOSE_DURATION_MS
                interpolator = CLOSE_INTERPOLATOR
                addListener(
                    object : AnimatorListenerAdapter() {
                        private var cancelled = false

                        override fun onAnimationCancel(animation: Animator) {
                            cancelled = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            if (!cancelled) {
                                currentAnimator = null
                                applyArrowsStateImmediate(false)
                            }
                        }
                    }
                )
            }
        currentAnimator = animSet
        animSet.start()
    }

    private fun applyArrowsStateImmediate(enabled: Boolean) {
        val arrowVisibility = if (enabled) VISIBLE else GONE
        leftArrow.visibility = arrowVisibility
        rightArrow.visibility = arrowVisibility
        leftArrow.alpha = 1f
        rightArrow.alpha = 1f
        container.scaleX = 1f
        container.scaleY = 1f
        container.alpha = 1f
        container.background?.mutate()?.alpha = if (enabled) OPAQUE_ALPHA else 0
        val layoutParams = container.layoutParams
        if (enabled) {
            layoutParams.height =
                context.resources.getDimensionPixelSize(R.dimen.smartspace_pagination_arrow_size)
            setPaddingRelative(paddingStart, 0, paddingEnd, paddingBottom)
        } else {
            layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            setPaddingRelative(paddingStart, savedPaddingTop, paddingEnd, paddingBottom)
        }
        container.layoutParams = layoutParams
        invalidate()
    }

    companion object {
        private const val OPAQUE_ALPHA = 255
        private const val OPEN_DURATION_MS = 250L
        private const val CLOSE_DURATION_MS = 180L
        private val OPEN_INTERPOLATOR = PathInterpolator(0.34f, 1.25f, 0.64f, 1f)
        private val CLOSE_INTERPOLATOR: Interpolator = Interpolators.EMPHASIZED_ACCELERATE
    }
}
