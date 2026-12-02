/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.policy

import android.app.Notification
import android.content.Context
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
import com.android.systemui.res.R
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
import javax.inject.Inject

/** Inflates assistant replies marked as animated as animated reply chips. */
class SmartReplyInflaterImplGoogle
@Inject
constructor(
    constants: SmartReplyConstants,
    keyguardDismissUtil: KeyguardDismissUtil,
    remoteInputManager: NotificationRemoteInputManager,
    smartReplyController: SmartReplyController,
    context: Context,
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
        if (!smartReplies.fromAssistant || !choice.isAnimatedReply()) {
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
                .inflate(R.layout.animated_action_button, parent, false) as Button
        button.apply {
            background = AnimatedActionBackgroundDrawable(context)
            // The attribution is only shown; the reply sends the plain text.
            val choiceToDeliver = choice.toString()
            text = formatChoiceWithAttribution(context, choice)
            choice.annotationValue(KEY_CONTENT_DESCRIPTION)?.let { contentDescription = it }
            val iconSize =
                context.resources.getDimensionPixelSize(R.dimen.animated_action_button_icon_size)
            AppCompatResources.getDrawable(context, R.drawable.ic_content_paste_spark)?.let {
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
                            parent.resources.getString(R.string.accessibility_send_smart_reply)
                        info.addAction(
                            AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, label)
                        )
                    }
                }
            (layoutParams as SmartReplyView.LayoutParams).mButtonType =
                SmartButtonType.ANIMATED_REPLY
        }
        return button
    }
}

/** Inflates assistant actions marked as animated as animated action chips. */
class SmartActionInflaterImplGoogle
@Inject
constructor(
    constants: SmartReplyConstants,
    activityStarter: ActivityStarter,
    smartReplyController: SmartReplyController,
    headsUpManager: HeadsUpManager,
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
        if (
            !smartActions.fromAssistant ||
                !action.extras.getBoolean(Notification.Action.EXTRA_IS_ANIMATED, false)
        ) {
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
                .inflate(R.layout.animated_action_button, parent, false) as Button
        button.apply {
            background = AnimatedActionBackgroundDrawable(context)
            text = formatChoiceWithAttribution(context, action.title)
            if (action.extras.containsKey(Notification.Action.EXTRA_CONTENT_DESCRIPTION)) {
                contentDescription =
                    action.extras.getString(Notification.Action.EXTRA_CONTENT_DESCRIPTION)
            }
            val iconSize =
                context.resources.getDimensionPixelSize(R.dimen.animated_action_button_icon_size)
            val iconDrawable =
                loadIconDrawableWithTimeout(action.getIcon(), packageContext, iconSize)?.mutate()
                    ?: GradientDrawable()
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
            (layoutParams as SmartReplyView.LayoutParams).mButtonType =
                SmartButtonType.ANIMATED_ACTION
        }
        return button
    }
}

private const val KEY_ATTRIBUTION_TEXT = "attributionText"
private const val KEY_CONTENT_DESCRIPTION = "contentDescription"
private const val KEY_IS_ANIMATED_REPLY = "isAnimatedReply"

private fun CharSequence.annotations(): Array<Annotation> =
    if (this is Spanned) getSpans(0, length, Annotation::class.java) else emptyArray()

private fun CharSequence.isAnimatedReply(): Boolean =
    annotations().any { it.key == KEY_IS_ANIMATED_REPLY && it.value == "1" }

private fun CharSequence.annotationValue(key: String): String? =
    annotations().firstOrNull { it.key == key }?.value

/** Appends the assistant attribution annotation, if any, in the attribution color. */
private fun formatChoiceWithAttribution(context: Context, choice: CharSequence): CharSequence {
    val color = context.getColor(R.color.animated_action_button_attribution_color)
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
