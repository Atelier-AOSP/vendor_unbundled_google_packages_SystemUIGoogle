/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace.utils;

import android.util.Log;
import android.view.View;

import com.android.systemui.bcsmartspace.R;

public abstract class ContentDescriptionUtil {
    public static final void setFormattedContentDescription(
            String tag, View view, CharSequence text, CharSequence iconDescription) {
        CharSequence contentDescription;
        if (text == null || text.length() == 0) {
            contentDescription = iconDescription;
        } else if (iconDescription == null || iconDescription.length() == 0) {
            contentDescription = text;
        } else {
            contentDescription =
                    view.getContext()
                            .getString(
                                    R.string.generic_smartspace_concatenated_desc,
                                    iconDescription,
                                    text);
        }
        Log.i(
                tag,
                String.format(
                        "setFormattedContentDescription: text=%s, iconDescription=%s,"
                                + " contentDescription=%s",
                        text, iconDescription, contentDescription));
        view.setContentDescription(contentDescription);
    }
}
