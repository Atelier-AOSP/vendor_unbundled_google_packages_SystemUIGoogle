/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;

/** Root view of the assistant UI window. */
public class AssistUIView extends FrameLayout {

    public AssistUIView(Context context) {
        this(context, null);
    }

    public AssistUIView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AssistUIView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AssistUIView(
            Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setClipChildren(false);
    }
}
