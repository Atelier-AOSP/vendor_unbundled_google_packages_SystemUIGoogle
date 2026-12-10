/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.stack

import android.content.Context
import com.android.systemui.statusbar.notification.stack.SectionOverlay
import com.android.systemui.statusbar.notification.stack.SectionOverlayProvider
import com.android.systemui.util.time.SystemClock
import javax.inject.Inject

/** Provides the overlay of the highlights notification section. */
class HighlightsSectionOverlayProviderGoogle
@Inject
constructor(
    // ??? Injected but never read in stock.
    private val clock: SystemClock
) : SectionOverlayProvider {

    // ??? Stock CP4A keeps only this class and its binding: the highlights section UI flag is off,
    // so R8 removed NotificationSectionsManager's overlay, this method and the overlay it created.
    // Returning null leaves the section without an overlay, which is what stock shows.
    override fun get(context: Context): SectionOverlay? = null
}
