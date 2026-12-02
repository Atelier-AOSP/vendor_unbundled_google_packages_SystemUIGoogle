/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks.mediashell;

import android.content.Context;
import android.util.AttributeSet;

import com.android.systemui.shared.shadow.DoubleShadowTextView;

import com.google.android.systemui.res.R;

/** Shows the cast name, following device name changes while attached. */
public class MediaShellStatusBarView extends DoubleShadowTextView {
    private final MediaShellInfo.Callback mCallback = this::updateName;
    private MediaShellInfo mMediaShellInfo;

    public MediaShellStatusBarView(Context context) {
        this(context, null);
    }

    public MediaShellStatusBarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MediaShellStatusBarView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public MediaShellStatusBarView(
            Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    /** Sets the source of the cast name. Must be called before the view is attached. */
    public void setMediaShellInfo(MediaShellInfo mediaShellInfo) {
        mMediaShellInfo = mediaShellInfo;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mMediaShellInfo == null) {
            throw new IllegalStateException("MediaShellInfo must be set before attaching");
        }
        mMediaShellInfo.addCallback(mCallback);
        updateName();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mMediaShellInfo == null) {
            throw new IllegalStateException("MediaShellInfo must be set before detaching");
        }
        mMediaShellInfo.removeCallback(mCallback);
    }

    private void updateName() {
        final String name = mMediaShellInfo.getName();
        setText(name);
        setContentDescription(
                getResources().getString(R.string.dream_cast_complication_description, name));
    }
}
