/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.policy

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Annotation
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.Button
import androidx.appcompat.content.res.AppCompatResources
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.res.R as AR
import com.android.systemui.statusbar.NotificationRemoteInputManager
import com.android.systemui.statusbar.SmartReplyController
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.headsup.HeadsUpManager
import com.android.systemui.statusbar.notification.row.AnimatedActionBackgroundDrawable
import com.android.systemui.statusbar.phone.KeyguardDismissUtil
import com.android.systemui.statusbar.policy.DelayedOnClickListener
import com.android.systemui.statusbar.policy.SmartActionInflaterImpl
import com.android.systemui.statusbar.policy.SmartReplyConstants
import com.android.systemui.statusbar.policy.SmartReplyInflaterImpl
import com.android.systemui.statusbar.policy.SmartReplyView
import com.android.systemui.statusbar.policy.SmartReplyView.SmartActions
import com.android.systemui.statusbar.policy.SmartReplyView.SmartButtonType
import com.android.systemui.statusbar.policy.SmartReplyView.SmartReplies
import com.android.systemui.statusbar.policy.loadIconDrawableWithTimeout
import com.android.systemui.util.time.SystemClock
import com.google.android.energyeffects.colors.EnergyColors
import com.google.android.systemui.button.AnimatedActionBackgroundGoogle
import com.google.android.systemui.dagger.GeminiIntelligenceModule.SUPPORTS_GEMINI_INTELLIGENCE
import com.google.android.systemui.res.R
import javax.inject.Inject
import javax.inject.Named

/** Inflates assistant replies marked as animated or branded as animated reply chips. */
class SmartReplyInflaterImplGoogle
@Inject
constructor(
    constants: SmartReplyConstants,
    keyguardDismissUtil: KeyguardDismissUtil,
    remoteInputManager: NotificationRemoteInputManager,
    smartReplyController: SmartReplyController,
    context: Context,
    private val clock: SystemClock,
    @Named(SUPPORTS_GEMINI_INTELLIGENCE) private val supportsGi: Boolean,
) :
    SmartReplyInflaterImpl(
        constants,
        keyguardDismissUtil,
        remoteInputManager,
        smartReplyController,
        context,
    ) {

    override fun inflateReplyButton(
        parent: SmartReplyView,
        entry: NotificationEntry,
        smartReplies: SmartReplies,
        replyIndex: Int,
        choice: CharSequence,
        delayOnClickListener: Boolean,
    ): Button {
        val isAnimatedReply = containsAnnotation(choice, KEY_IS_ANIMATED_REPLY)
        val hasBrandedIcon = containsAnnotation(choice, KEY_BRANDED_ICON)
        if (!smartReplies.fromAssistant || !(isAnimatedReply || hasBrandedIcon)) {
            return super.inflateReplyButton(
                parent,
                entry,
                smartReplies,
                replyIndex,
                choice,
                delayOnClickListener,
            )
        }
        val button =
            LayoutInflater.from(parent.context)
                .inflate(AR.layout.animated_action_button, parent, false) as Button
        button.apply {
            background =
                if (supportsGi) {
                    // ??? Stock also passes the stripped parameter after isPhishing.
                    AnimatedActionBackgroundGoogle(
                        context,
                        clock,
                        insetVertical =
                            context.resources.getDimensionPixelSize(
                                AR.dimen.animated_action_button_inset_vertical
                            ),
                    )
                } else {
                    AnimatedActionBackgroundDrawable(context)
                }
            // The attribution is only shown; the reply sends the plain text.
            val choiceToDeliver = choice.toString()
            text = formatChoiceWithAttribution(context, choice)
            choice.annotationValue(KEY_CONTENT_DESCRIPTION)?.let { contentDescription = it }
            val iconSize =
                context.resources.getDimensionPixelSize(AR.dimen.animated_action_button_icon_size)
            val icon =
                if (hasBrandedIcon) {
                    AppCompatResources.getDrawable(context, R.drawable.ic_branded_spark)
                        ?.let { createBrandedIcon(context, it) }
                } else {
                    AppCompatResources.getDrawable(context, AR.drawable.ic_content_paste_spark)
                }
            icon?.let {
                it.setBounds(0, 0, iconSize, iconSize)
                setCompoundDrawablesRelative(it, null, null, null)
            }
            val onClickListener = View.OnClickListener {
                onSmartReplyClick(entry, smartReplies, replyIndex, parent, this, choiceToDeliver)
            }
            setOnClickListener(
                if (delayOnClickListener) {
                    DelayedOnClickListener(onClickListener, constants.onClickInitDelay)
                } else {
                    onClickListener
                }
            )
            accessibilityDelegate =
                object : View.AccessibilityDelegate() {
                    override fun onInitializeAccessibilityNodeInfo(
                        host: View,
                        info: AccessibilityNodeInfo,
                    ) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        val label =
                            parent.resources.getString(AR.string.accessibility_send_smart_reply)
                        info.addAction(
                            AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, label)
                        )
                    }
                }
            (layoutParams as SmartReplyView.LayoutParams).buttonType =
                SmartButtonType.ANIMATED_REPLY
        }
        return button
    }

    private fun containsAnnotation(
        text: CharSequence,
        key: String,
        value: String = ANNOTATION_VALUE_TRUE,
    ): Boolean = text.annotations().any { it.key == key && it.value == value }

    /** Fills the white-tinted [icon] with the energy gradient of the primary color. */
    private fun createBrandedIcon(context: Context, icon: Drawable): Drawable {
        val primaryColor = context.getColor(com.android.internal.R.color.materialColorPrimary)
        val energyColors =
            EnergyColors.of(com.android.internal.R.color.materialColorPrimary, context)
        val colors = intArrayOf(primaryColor, energyColors.mid, energyColors.end)
        val width = icon.intrinsicWidth
        val height = icon.intrinsicHeight
        if (width <= 0 || height <= 0) {
            return icon
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        icon.mutate().apply {
            setTint(Color.WHITE)
            setBounds(0, 0, width, height)
            draw(canvas)
        }
        val w = width.toFloat()
        val h = height.toFloat()
        val paint =
            Paint().apply {
                shader =
                    LinearGradient(
                        w * 0.25f,
                        h * 0.25f,
                        w * 0.75f,
                        h * 0.75f,
                        colors,
                        null,
                        Shader.TileMode.CLAMP,
                    )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            }
        canvas.drawRect(0f, 0f, w, h, paint)
        return BitmapDrawable(context.resources, bitmap)
    }
}

/**
 * Inflates assistant actions marked as animated, and phishing warnings with Gemini Intelligence, as
 * animated action chips.
 */
class SmartActionInflaterImplGoogle
@Inject
constructor(
    constants: SmartReplyConstants,
    activityStarter: ActivityStarter,
    smartReplyController: SmartReplyController,
    headsUpManager: HeadsUpManager,
    private val clock: SystemClock,
    @Named(SUPPORTS_GEMINI_INTELLIGENCE) private val supportsGi: Boolean,
) : SmartActionInflaterImpl(constants, activityStarter, smartReplyController, headsUpManager) {

    override fun inflateActionButton(
        parent: ViewGroup,
        entry: NotificationEntry,
        smartActions: SmartActions,
        actionIndex: Int,
        action: Notification.Action,
        delayOnClickListener: Boolean,
        packageContext: Context,
    ): Button {
        val isTextClassifierAction = action.extras.getBoolean(EXTRA_IS_TC_ACTION)
        val isAnimated =
            smartActions.fromAssistant &&
                action.extras.getBoolean(Notification.Action.EXTRA_IS_ANIMATED)
        if (isTextClassifierAction && isAnimated) {
            return super.inflateActionButton(
                    parent,
                    entry,
                    smartActions,
                    actionIndex,
                    action,
                    delayOnClickListener,
                    packageContext,
                )
                .apply {
                    (layoutParams as SmartReplyView.LayoutParams).buttonType =
                        SmartButtonType.ANIMATED_ACTION
                }
        }
        val isPhishing =
            supportsGi &&
                action.isContextual &&
                action.semanticAction ==
                    Notification.Action.SEMANTIC_ACTION_CONVERSATION_IS_PHISHING &&
                action.extras.getBoolean(EXTRA_PHISHING_ANIMATED_SMARTACTION)
        if (!isAnimated && !isPhishing) {
            return super.inflateActionButton(
                parent,
                entry,
                smartActions,
                actionIndex,
                action,
                delayOnClickListener,
                packageContext,
            )
        }
        val button =
            LayoutInflater.from(parent.context)
                .inflate(AR.layout.animated_action_button, parent, false) as Button
        button.apply {
            background =
                if (supportsGi) {
                    // ??? Stock also passes the stripped parameter after isPhishing.
                    AnimatedActionBackgroundGoogle(
                        context,
                        clock,
                        isPhishing,
                        context.resources.getDimensionPixelSize(
                            AR.dimen.animated_action_button_inset_vertical
                        ),
                    )
                } else {
                    AnimatedActionBackgroundDrawable(context)
                }
            text = formatChoiceWithAttribution(context, action.title)
            if (action.extras.containsKey(Notification.Action.EXTRA_CONTENT_DESCRIPTION)) {
                contentDescription =
                    action.extras.getString(Notification.Action.EXTRA_CONTENT_DESCRIPTION)
            }
            val iconSize =
                if (isPhishing) {
                    context.resources.getDimensionPixelSize(
                        R.dimen.phishing_animated_action_button_icon_size
                    )
                } else {
                    context.resources.getDimensionPixelSize(
                        AR.dimen.animated_action_button_icon_size
                    )
                }
            val iconDrawable =
                loadIconDrawableWithTimeout(action.getIcon(), packageContext, iconSize)?.mutate()
                    ?: GradientDrawable()
            if (isPhishing) {
                iconDrawable.setTint(
                    context.getColor(R.color.phishing_animated_action_button_icon_color)
                )
            }
            iconDrawable.setBounds(0, 0, iconSize, iconSize)
            setCompoundDrawablesRelative(iconDrawable, null, null, null)
            val onClickListener = View.OnClickListener {
                onSmartActionClick(entry, smartActions, actionIndex, action)
            }
            setOnClickListener(
                if (delayOnClickListener) {
                    DelayedOnClickListener(onClickListener, constants.onClickInitDelay)
                } else {
                    onClickListener
                }
            )
            (layoutParams as SmartReplyView.LayoutParams).buttonType =
                SmartButtonType.ANIMATED_ACTION
        }
        return button
    }
}

private const val EXTRA_IS_TC_ACTION = "android.view.textclassifier.extra.IS_TC_ACTION"
private const val EXTRA_PHISHING_ANIMATED_SMARTACTION =
    "android.scamdetection.EXTRA_PHISHING_ANIMATED_SMARTACTION"

private const val KEY_ATTRIBUTION_TEXT = "attributionText"
private const val KEY_BRANDED_ICON = "brandedIcon"
private const val KEY_CONTENT_DESCRIPTION = "contentDescription"
private const val KEY_IS_ANIMATED_REPLY = "isAnimatedReply"
private const val ANNOTATION_VALUE_TRUE = "1"

private fun CharSequence.annotations(): Array<Annotation> =
    if (this is Spanned) getSpans(0, length, Annotation::class.java) else emptyArray()

private fun CharSequence.annotationValue(key: String): String? =
    annotations().firstOrNull { it.key == key }?.value

/** Appends the assistant attribution annotation, if any, in the attribution color. */
private fun formatChoiceWithAttribution(context: Context, choice: CharSequence): CharSequence {
    val color = context.getColor(AR.color.animated_action_button_attribution_color)
    if (choice is Spanned) {
        for (annotation in choice.getSpans(0, choice.length, Annotation::class.java)) {
            if (annotation.key == KEY_ATTRIBUTION_TEXT) {
                return SpannableStringBuilder(choice).apply {
                    append(" ${annotation.value}")
                    setSpan(
                        ForegroundColorSpan(color),
                        choice.length,
                        length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
        }
    }
    return choice.toString()
}
