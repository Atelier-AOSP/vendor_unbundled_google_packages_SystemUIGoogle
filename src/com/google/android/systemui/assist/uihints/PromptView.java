/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.systemui.assist.AssistManager;

import com.google.android.systemui.res.R;

/** Shows the invocation hint ("squeeze" or "swipe") while the assistant gesture progresses. */
public class PromptView extends TextView {
    private static final float HIDE_PROGRESS = 0.8f;
    // Stock folds 0.8f * 0.4f, which is 0.32000002f rather than 0.32f.
    private static final float FULL_ALPHA_PROGRESS = HIDE_PROGRESS * 0.4f;

    private final DecelerateInterpolator mDecelerateInterpolator = new DecelerateInterpolator(2f);
    private final Configuration mLastConfig = new Configuration();
    private final int mTextColorDark;
    private final int mTextColorLight;
    private final float mRiseDistance;

    private boolean mHasDarkBackground = false;
    private boolean mEnabled = false;
    private int mLastInvocationType = AssistManager.INVOCATION_TYPE_UNKNOWN;
    private String mHandleString;
    private String mSqueezeString;

    public PromptView(Context context) {
        this(context, null);
    }

    public PromptView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PromptView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public PromptView(
            Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mTextColorDark = getContext().getColor(R.color.transcription_text_dark);
        mTextColorLight = getContext().getColor(R.color.transcription_text_light);
        mRiseDistance = getResources().getDimension(R.dimen.assist_prompt_rise_distance);
        mHandleString = getResources().getString(R.string.handle_invocation_prompt);
        mSqueezeString = getResources().getString(R.string.squeeze_invocation_prompt);
        setHasDarkBackground(!mHasDarkBackground);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        mHandleString = getResources().getString(R.string.handle_invocation_prompt);
        mSqueezeString = getResources().getString(R.string.squeeze_invocation_prompt);
        int changes = mLastConfig.updateFrom(newConfig);
        boolean densityChanged = (changes & ActivityInfo.CONFIG_DENSITY) != 0;
        boolean fontScaleChanged = (changes & ActivityInfo.CONFIG_FONT_SCALE) != 0;
        if (densityChanged || fontScaleChanged) {
            setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    mContext.getResources().getDimension(R.dimen.transcription_text_size));
            updateViewHeight();
        }
    }

    @Override
    protected void onFinishInflate() {
        updateViewHeight();
    }

    void setHasDarkBackground(boolean hasDarkBackground) {
        if (hasDarkBackground == mHasDarkBackground) {
            return;
        }

        setTextColor(hasDarkBackground ? mTextColorDark : mTextColorLight);
        mHasDarkBackground = hasDarkBackground;
    }

    void enable() {
        mEnabled = true;
    }

    void disable() {
        mEnabled = false;
        setVisibility(GONE);
    }

    void onInvocationProgress(int type, float progress) {
        if (progress > 1) {
            return;
        }
        if (progress == 0) {
            setVisibility(GONE);
            setAlpha(0);
            setTranslationY(0);
            mLastInvocationType = AssistManager.INVOCATION_TYPE_UNKNOWN;
            return;
        }
        if (!mEnabled) {
            return;
        }

        if (type == AssistManager.INVOCATION_TYPE_GESTURE) {
            if (mLastInvocationType != type) {
                mLastInvocationType = type;
                setText(mHandleString);
                announceForAccessibility(mHandleString);
            }
        } else if (type == AssistManager.INVOCATION_TYPE_OTHER) {
            if (mLastInvocationType != type) {
                mLastInvocationType = type;
                setText(mSqueezeString);
                announceForAccessibility(mSqueezeString);
            }
        } else {
            mLastInvocationType = AssistManager.INVOCATION_TYPE_UNKNOWN;
            setText("");
        }

        setVisibility(VISIBLE);
        setTranslationY(-mRiseDistance * progress);
        if (type != AssistManager.INVOCATION_TYPE_OTHER && progress > HIDE_PROGRESS) {
            setAlpha(0);
        } else if (progress > FULL_ALPHA_PROGRESS) {
            setAlpha(1);
        } else {
            setAlpha(mDecelerateInterpolator.getInterpolation(progress / FULL_ALPHA_PROGRESS));
        }
    }

    private void updateViewHeight() {
        ViewGroup.LayoutParams layoutParams = getLayoutParams();
        if (layoutParams != null) {
            layoutParams.height =
                    (int)
                            (mContext.getResources().getDimension(R.dimen.transcription_text_size)
                                    + getResources()
                                            .getDimension(R.dimen.assist_prompt_start_height)
                                    + mRiseDistance);
        }
        requestLayout();
    }
}
