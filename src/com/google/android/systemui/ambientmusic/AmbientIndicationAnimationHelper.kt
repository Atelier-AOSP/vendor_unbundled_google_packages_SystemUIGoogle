/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.ambientmusic

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Trace
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import com.android.systemui.monet.ColorScheme
import com.android.systemui.util.concurrency.DelayableExecutor
import com.google.android.systemui.res.R
import com.google.ux.material.libmonet.dynamiccolor.MaterialDynamicColors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object AmbientIndicationAnimationHelper {

    fun animateActionButtonsAlphaWithSpring(
        buttonView: View,
        iconView: View,
        actionContainer: View,
        targetAlpha: Float,
        iconAnimThreshold: Float,
    ) {
        if (buttonView.visibility == View.GONE) return

        val isFadingIn = targetAlpha == 1.0f
        val hasTriggeredIconAnim = AtomicBoolean(false)
        val springForce =
            if (isFadingIn) {
                AmbientIndicationAnimationUtils.defaultEffectsSpec
            } else {
                AmbientIndicationAnimationUtils.fastEffectsSpec
            }

        val updateListener =
            object : DynamicAnimation.OnAnimationUpdateListener {
                override fun onAnimationUpdate(
                    animation: DynamicAnimation<*>,
                    value: Float,
                    velocity: Float,
                ) {
                    if (isFadingIn && value >= iconAnimThreshold) {
                        AmbientIndicationAnimationUtils.animateAlpha(
                            iconView,
                            targetAlpha,
                            null,
                            Runnable {},
                            springForce,
                        )
                        animation.removeUpdateListener(this)
                        return
                    }
                    if (!isFadingIn && value <= iconAnimThreshold && !hasTriggeredIconAnim.get()) {
                        AmbientIndicationAnimationUtils.animateAlpha(
                            iconView,
                            targetAlpha,
                            null,
                            Runnable {},
                            springForce,
                        )
                        hasTriggeredIconAnim.set(true)
                    }
                    if (isFadingIn || value > 0.2f) {
                        return
                    }
                    buttonView.visibility = View.INVISIBLE
                    animation.removeUpdateListener(this)
                }
            }

        val onEndListener = Runnable {
            if (!isFadingIn) {
                actionContainer.visibility = View.GONE
            }
        }

        AmbientIndicationAnimationUtils.animateAlpha(
            buttonView,
            targetAlpha,
            updateListener,
            onEndListener,
            springForce,
        )
    }

    fun animateBackgroundArtworkInCollapse(view: ImageView) {
        AmbientIndicationAnimationUtils.animateAlpha(
            view,
            0.0f,
            DynamicAnimation.OnAnimationUpdateListener { animation, value, _ ->
                if (value <= 0.1f) {
                    animation.cancel()
                }
            },
            Runnable {
                view.background = null
                view.setImageDrawable(null)
                view.alpha = 1.0f
                view.visibility = View.GONE
            },
            AmbientIndicationAnimationUtils.defaultEffectsSpec,
        )
        val springForce = AmbientIndicationAnimationUtils.defaultSpatialSpec
        val scaleAnim = SpringAnimation(view, DynamicAnimation.SCALE_X, 1.0f)
        scaleAnim.spring = AmbientIndicationAnimationUtils.copySpringForce(springForce, 1.0f)
        scaleAnim.start()
    }

    fun animateBackgroundArtworkInExpand(
        context: Context,
        mainExecutor: DelayableExecutor,
        view: ImageView,
        toSrc: Drawable?,
        colorScheme: ColorScheme?,
    ) {
        val background = view.background
        val toBgColor =
            if (colorScheme != null) {
                colorScheme.materialScheme.secondaryPalette.tone(20)
            } else {
                context.getColor(com.android.internal.R.color.materialColorSurfaceContainer)
            }
        val bgAnimationEnd = Runnable {
            if (toSrc == null) {
                Trace.endAsyncSection("bind_artwork", 3)
            }
        }

        fun startToSrcAnimation() {
            toSrc ?: return

            toSrc.alpha = 0
            view.setImageDrawable(toSrc)

            val layerDrawable = toSrc as LayerDrawable
            val springForce = AmbientIndicationAnimationUtils.slowEffectsSpec

            AmbientIndicationAnimationUtils.animateLayeredDrawableAlpha(
                layerDrawable,
                view,
                255,
                null,
                Runnable { Trace.endAsyncSection("bind_artwork", 3) },
                springForce,
            )

            val spatialSpringForce = AmbientIndicationAnimationUtils.defaultSpatialSpec
            val scaleAnimation = SpringAnimation(view, DynamicAnimation.SCALE_X, 1.05f)
            scaleAnimation.spring =
                AmbientIndicationAnimationUtils.copySpringForce(spatialSpringForce, 1.05f)
            scaleAnimation.start()
        }

        if (background == null) {
            mainExecutor.executeDelayed(
                Runnable {
                    val colorDrawable = ColorDrawable(0)
                    view.background = colorDrawable
                    animateDrawableColor(colorDrawable, 0, toBgColor, bgAnimationEnd) {
                        drawable,
                        color ->
                        (drawable as ColorDrawable).color = color
                    }
                    startToSrcAnimation()
                },
                33L,
            )
        } else {
            val colorDrawable = background as? ColorDrawable
            if (colorDrawable != null) {
                animateDrawableColor(
                    colorDrawable,
                    getBackgroundColor(view),
                    toBgColor,
                    bgAnimationEnd,
                ) { drawable, color ->
                    (drawable as ColorDrawable).color = color
                }
            }
            startToSrcAnimation()
        }
    }

    fun animateDrawableColor(
        drawable: Any,
        fromColor: Int,
        toColor: Int,
        onEnd: Runnable,
        setColor: (Any, Int) -> Unit,
    ) {
        if (fromColor == toColor) {
            setColor(drawable, toColor)
            return
        }
        val animator = ValueAnimator.ofObject(ArgbEvaluator(), fromColor, toColor)
        animator.duration = 200L
        animator.addUpdateListener { animation ->
            setColor(drawable, animation.animatedValue as Int)
        }
        animator.addListener(
            object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd.run()
                }
            }
        )
        animator.start()
    }

    // ??? name: R8 inlined this; only its end action survives, merged into
    // AmbientIndicationAnimationHelper$animateBackgroundArtworkInCollapse$2.
    fun animateIconAndThumbnailOnCollapseNoAlbumArt(
        iconView: ImageView,
        toIconDrawable: Drawable?,
    ) {
        AmbientIndicationAnimationUtils.animateDrawableAlpha(
            iconView.background!!,
            iconView,
            0,
            null,
            Runnable { iconView.background = null },
            AmbientIndicationAnimationUtils.defaultEffectsSpec,
        )
        animateIconTransition(iconView, toIconDrawable)
    }

    fun animateIconAndThumbnailOnCollapseWithAlbumArt(
        iconView: ImageView,
        toIconDrawable: Drawable?,
    ) {
        val background = iconView.background
        val hasTriggeredIconSwap = AtomicBoolean(false)
        toIconDrawable!!.alpha = 0
        iconView.setImageDrawable(toIconDrawable)
        AmbientIndicationAnimationUtils.animateDrawableAlpha(
            background!!,
            iconView,
            0,
            DynamicAnimation.OnAnimationUpdateListener { animation, value, _ ->
                if (value <= 25.5f) {
                    animation.cancel()
                }
                if (!hasTriggeredIconSwap.get() && value <= 191.25f) {
                    AmbientIndicationAnimationUtils.animateDrawableAlpha(
                        iconView.drawable,
                        iconView,
                        255,
                        null,
                        Runnable {},
                        AmbientIndicationAnimationUtils.defaultEffectsSpec,
                    )
                    hasTriggeredIconSwap.set(true)
                }
            },
            Runnable { iconView.background = null },
            AmbientIndicationAnimationUtils.defaultEffectsSpec,
        )
    }

    fun animateIconAndThumbnailOnExpandNoAlbumArt(context: Context, iconView: ImageView) {
        val fallbackColor =
            context.getColor(com.android.internal.R.color.materialColorSurfaceContainerHighest)
        val currentTint = iconView.imageTintList
        val colorAnimator =
            ValueAnimator.ofArgb(
                currentTint?.defaultColor ?: 0,
                context.getColor(com.android.internal.R.color.materialColorOnSurfaceVariant),
            )
        colorAnimator.duration = 200L
        colorAnimator.addUpdateListener { animator ->
            iconView.imageTintList = ColorStateList.valueOf(animator.animatedValue as Int)
        }
        colorAnimator.start()

        val colorDrawable = ColorDrawable(fallbackColor)
        val noteDrawable = context.getDrawable(R.drawable.ic_now_playing_music_note)
        colorDrawable.alpha = 0
        iconView.background = colorDrawable
        AmbientIndicationAnimationUtils.animateDrawableAlpha(
            colorDrawable,
            iconView,
            255,
            null,
            Runnable {},
            AmbientIndicationAnimationUtils.defaultEffectsSpec,
        )
        if (noteDrawable != null) {
            animateIconTransition(iconView, noteDrawable)
        }
    }

    fun animateIconAndThumbnailOnExpandWithAlbumArt(iconView: ImageView, toBgDrawable: Drawable) {
        val currentIconDrawable = iconView.drawable
        val hasTriggeredBgDrawableAnim = AtomicBoolean(false)
        AmbientIndicationAnimationUtils.animateDrawableAlpha(
            currentIconDrawable!!,
            iconView,
            0,
            DynamicAnimation.OnAnimationUpdateListener { _, value, _ ->
                if (!hasTriggeredBgDrawableAnim.get() && value <= 114.75f) {
                    toBgDrawable.alpha = 0
                    iconView.background = toBgDrawable
                    AmbientIndicationAnimationUtils.animateDrawableAlpha(
                        toBgDrawable,
                        iconView,
                        255,
                        null,
                        Runnable {},
                        AmbientIndicationAnimationUtils.defaultEffectsSpec,
                    )
                    hasTriggeredBgDrawableAnim.set(true)
                }
            },
            Runnable { iconView.imageTintList = null },
            AmbientIndicationAnimationUtils.fastEffectsSpec,
        )
    }

    fun animateIconTransition(iconView: ImageView, toIconDrawable: Drawable?) {
        AmbientIndicationAnimationUtils.animateDrawableAlpha(
            iconView.drawable,
            iconView,
            0,
            object : DynamicAnimation.OnAnimationUpdateListener {
                override fun onAnimationUpdate(
                    animation: DynamicAnimation<*>,
                    value: Float,
                    velocity: Float,
                ) {
                    if (value <= 51.0f) {
                        animation.removeUpdateListener(this)
                        toIconDrawable!!.alpha = 0
                        iconView.setImageDrawable(toIconDrawable)
                        AmbientIndicationAnimationUtils.animateDrawableAlpha(
                            toIconDrawable,
                            iconView,
                            255,
                            null,
                            Runnable {},
                            AmbientIndicationAnimationUtils.defaultEffectsSpec,
                        )
                        animation.cancel()
                    }
                }
            },
            Runnable {},
            AmbientIndicationAnimationUtils.fastEffectsSpec,
        )
    }

    fun animateTextColors(
        context: Context,
        textViews: List<TextView>,
        hasArtwork: Boolean,
        textColor: Int,
    ) {
        var targetColor = textColor
        val fromColor = textViews.first().textColors.defaultColor
        if (!hasArtwork) {
            targetColor = context.getColor(com.android.internal.R.color.materialColorOnSurface)
        }
        val colorAnimator = ValueAnimator.ofArgb(fromColor, targetColor)
        colorAnimator.duration = 200L
        colorAnimator.addUpdateListener { animator ->
            val color = animator.animatedValue as Int
            for (tv in textViews) tv.setTextColor(color)
        }
        colorAnimator.start()
    }

    fun getBackgroundColor(view: View): Int {
        return when (val background = view.background) {
            is GradientDrawable -> background.color?.defaultColor ?: 0
            is ColorDrawable -> background.color
            else -> 0
        }
    }

    fun performFirstRecognitionAnimation(view: View, translationY: Float) {
        view.translationY = translationY
        view.alpha = 0.0f
        AmbientIndicationAnimationUtils.animateTranslationY(
            view,
            0.0f,
            null,
            Runnable {},
            AmbientIndicationAnimationUtils.slowSpatialSpec,
        )
        AmbientIndicationAnimationUtils.animateAlpha(
            view,
            1.0f,
            null,
            Runnable { Trace.endAsyncSection("first_recognition_animation", 1) },
            AmbientIndicationAnimationUtils.slowEffectsSpec,
        )
    }

    fun performSongSearchingAnimation(
        view: View,
        translationY: Float,
        mainExecutor: DelayableExecutor,
    ) {
        view.translationY = translationY
        view.alpha = 0.0f
        AmbientIndicationAnimationUtils.animateTranslationY(
            view,
            0.0f,
            null,
            null,
            AmbientIndicationAnimationUtils.fastSpatialSpec,
        )
        mainExecutor.executeDelayed(
            Runnable {
                AmbientIndicationAnimationUtils.animateAlpha(
                    view,
                    1.0f,
                    null,
                    null,
                    AmbientIndicationAnimationUtils.defaultEffectsSpec,
                )
            },
            50L,
        )
    }

    fun runSongChangeContentSlide(
        realSet: View,
        realArtist: TextView,
        realSong: TextView,
        tempSet: View,
        tempArtist: TextView,
        tempSong: TextView,
        translationY: Float,
        container: View,
        newSong: CharSequence?,
        newArtist: CharSequence?,
    ) {
        tempSong.text = newSong
        tempArtist.text = newArtist
        tempSet.translationY = translationY
        tempSet.alpha = 1.0f
        tempSong.alpha = 0.0f
        tempArtist.alpha = 0.0f
        val springForce = AmbientIndicationAnimationUtils.slowSpatialSpec
        AmbientIndicationAnimationUtils.animateTranslationY(
            realSet,
            -translationY,
            null,
            null,
            springForce,
        )
        AmbientIndicationAnimationUtils.animateAlpha(
            realSet,
            0.0f,
            null,
            null,
            AmbientIndicationAnimationUtils.fastEffectsSpec,
        )

        val animationEndCounter = AtomicInteger(3)
        val finalSwapAction = Runnable {
            realSong.text = newSong
            realArtist.text = newArtist
            realSet.translationY = 0.0f
            realSet.alpha = 1.0f
            tempSet.alpha = 0.0f
            tempSong.text = null
            tempArtist.text = null
            if (realSet.layoutParams.width != ViewGroup.LayoutParams.WRAP_CONTENT) {
                realSet.layoutParams.width = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            container.translationX = 0.0f
        }
        val sharedOnEndListener = Runnable {
            if (animationEndCounter.decrementAndGet() == 0) {
                finalSwapAction.run()
            }
        }
        val tempArtistUpdateListener =
            object : DynamicAnimation.OnAnimationUpdateListener {
                override fun onAnimationUpdate(
                    animation: DynamicAnimation<*>,
                    value: Float,
                    velocity: Float,
                ) {
                    if (value >= 0.35f) {
                        AmbientIndicationAnimationUtils.animateAlpha(
                            tempArtist,
                            1.0f,
                            null,
                            sharedOnEndListener,
                            AmbientIndicationAnimationUtils.slowEffectsSpec,
                        )
                        animation.removeUpdateListener(this)
                    }
                }
            }
        val tempSetUpdateListener =
            object : DynamicAnimation.OnAnimationUpdateListener {
                override fun onAnimationUpdate(
                    animation: DynamicAnimation<*>,
                    value: Float,
                    velocity: Float,
                ) {
                    if (value <= 44.65f) {
                        AmbientIndicationAnimationUtils.animateAlpha(
                            tempSong,
                            1.0f,
                            tempArtistUpdateListener,
                            sharedOnEndListener,
                            AmbientIndicationAnimationUtils.defaultEffectsSpec,
                        )
                        animation.removeUpdateListener(this)
                    }
                }
            }
        AmbientIndicationAnimationUtils.animateTranslationY(
            tempSet,
            0.0f,
            tempSetUpdateListener,
            sharedOnEndListener,
            springForce,
        )
    }

    fun updateActionContainerColors(
        context: Context,
        containers: List<View>,
        icons: List<ImageView>,
        colorScheme: ColorScheme?,
    ) {
        val dynamicScheme = colorScheme?.materialScheme
        val containerTargetColor =
            if (dynamicScheme != null) {
                MaterialDynamicColors().primaryFixed().getArgb(dynamicScheme)
            } else {
                context.getColor(com.android.internal.R.color.materialColorPrimaryContainer)
            }
        val iconTargetColor =
            if (dynamicScheme != null) {
                MaterialDynamicColors().onPrimaryFixed().getArgb(dynamicScheme)
            } else {
                context.getColor(com.android.internal.R.color.materialColorOnPrimaryContainer)
            }
        val containerFromColor = getBackgroundColor(containers.first())
        val iconFromColor = icons.first().imageTintList?.defaultColor ?: 0

        for (view in containers) {
            val gradientDrawable = view.background as? GradientDrawable
            if (gradientDrawable != null) {
                animateDrawableColor(
                    gradientDrawable,
                    containerFromColor,
                    containerTargetColor,
                    Runnable {},
                ) { drawable, color ->
                    (drawable as GradientDrawable).setColor(color)
                }
            }
        }
        for (icon in icons) {
            val colorAnimator = ValueAnimator.ofArgb(iconFromColor, iconTargetColor)
            colorAnimator.duration = 200L
            colorAnimator.addUpdateListener { animator ->
                icon.imageTintList = ColorStateList.valueOf(animator.animatedValue as Int)
            }
            colorAnimator.start()
        }
    }
}
