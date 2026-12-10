/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.selectiontoolbar.app.ui

import android.content.Context
import android.text.Annotation
import android.text.Spanned
import android.view.View
import android.view.selectiontoolbar.ToolbarMenuItem
import com.android.systemui.selectiontoolbar.app.ui.SelectionToolbarActionInflaterImpl
import com.android.systemui.util.time.SystemClock
import com.google.android.systemui.dagger.GeminiIntelligenceModule.SUPPORTS_GEMINI_INTELLIGENCE
import javax.inject.Inject
import javax.inject.Named

/** Inflates selection toolbar buttons and checks them for Gemini Intelligence branding. */
class SelectionToolbarActionInflaterGoogle
@Inject
constructor(
    // ??? Both are injected but never read in stock; whatever used them was removed.
    private val clock: SystemClock,
    @Named(SUPPORTS_GEMINI_INTELLIGENCE) private val supportsGeminiIntelligence: Boolean,
) : SelectionToolbarActionInflaterImpl() {

    override fun createMenuItemButton(
        context: Context,
        menuItem: ToolbarMenuItem?,
        iconTextSpacing: Int,
        showIcon: Boolean,
        isPositionedBelowToolbar: Boolean,
    ): View? {
        val menuItemButton =
            super.createMenuItemButton(
                context,
                menuItem,
                iconTextSpacing,
                showIcon,
                isPositionedBelowToolbar,
            )
        // ??? Stock computes this and drops it; the branding it would apply is lost.
        useGiBranding(menuItem)
        return menuItemButton
    }

    private fun useGiBranding(menuItem: ToolbarMenuItem?): Boolean {
        val title = menuItem?.title as? Spanned ?: return false
        return title.getSpans(0, title.length, Annotation::class.java).any {
            it.key == KEY_USE_GI_BRANDING && it.value == VALUE_TRUE
        }
    }

    companion object {
        private const val KEY_USE_GI_BRANDING =
            "com.google.android.textclassifier.extra.USE_GI_BRANDING"
        private const val VALUE_TRUE = "true"
    }
}
