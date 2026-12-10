/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator

import android.content.Context
import android.graphics.drawable.Drawable
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.notification.collection.coordinator.SummarizationDecorator
import com.google.android.systemui.dagger.GeminiIntelligenceModule.SUPPORTS_GEMINI_INTELLIGENCE
import javax.inject.Inject
import javax.inject.Named

/** Uses the animated Gemini Intelligence summarization icon where the feature is supported. */
class SummarizationDecoratorGoogle
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    @Named(SUPPORTS_GEMINI_INTELLIGENCE) private val supportsGeminiIntelligence: Boolean,
) : SummarizationDecorator(context) {

    override fun getIconRes(): Drawable? =
        if (supportsGeminiIntelligence) {
            AnimatedSummarizationDrawable(context)
        } else {
            super.getIconRes()
        }

    override fun getEndStateIconRes(): Drawable? =
        if (supportsGeminiIntelligence) {
            StaticSummarizationDrawable(context)
        } else {
            super.getEndStateIconRes()
        }
}
