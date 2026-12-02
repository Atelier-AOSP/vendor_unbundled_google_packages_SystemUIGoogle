/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace.utils

import android.util.Log
import android.view.View
import com.android.systemui.bcsmartspace.R

object ContentDescriptionUtil {
    @JvmStatic
    fun setFormattedContentDescription(
        tag: String,
        view: View,
        text: CharSequence?,
        iconDescription: CharSequence?,
    ) {
        val contentDescription =
            if (text.isNullOrEmpty()) {
                iconDescription
            } else if (iconDescription.isNullOrEmpty()) {
                text
            } else {
                view.context.getString(
                    R.string.generic_smartspace_concatenated_desc,
                    iconDescription,
                    text,
                )
            }
        Log.i(
            tag,
            String.format(
                "setFormattedContentDescription: text=%s, iconDescription=%s," +
                    " contentDescription=%s",
                text,
                iconDescription,
                contentDescription,
            ),
        )
        view.contentDescription = contentDescription
    }
}
