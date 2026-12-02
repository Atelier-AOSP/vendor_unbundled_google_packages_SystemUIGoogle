/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.content.res.Resources;
import android.util.AttributeSet;
import android.util.MathUtils;

import androidx.annotation.Nullable;

import com.android.systemui.assist.ui.CornerPathRenderer;
import com.android.systemui.assist.ui.InvocationLightsView;
import com.android.systemui.assist.ui.PathSpecCornerPathRenderer;
import com.android.systemui.assist.ui.PerimeterPathGuide;

import com.google.android.systemui.res.R;

/** Invocation lights in the Google colors, which also follow the gesture past completion. */
public class AssistantInvocationLightsView extends InvocationLightsView {
    // Same as InvocationLightsView's private MINIMUM_CORNER_RATIO.
    private static final float MINIMUM_CORNER_RATIO = .6f;

    private final int mColorRed;
    private final int mColorYellow;
    private final int mColorBlue;
    private final int mColorGreen;

    public AssistantInvocationLightsView(Context context) {
        this(context, null);
    }

    public AssistantInvocationLightsView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AssistantInvocationLightsView(
            Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AssistantInvocationLightsView(
            Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        Resources res = context.getResources();
        mColorRed = res.getColor(R.color.edge_light_red);
        mColorYellow = res.getColor(R.color.edge_light_yellow);
        mColorBlue = res.getColor(R.color.edge_light_blue);
        mColorGreen = res.getColor(R.color.edge_light_green);
    }

    /** Uses the Google colors when the Google app is the assistant, else the nav bar color. */
    public void setGoogleAssistant(boolean isGoogleAssistant) {
        if (isGoogleAssistant) {
            setColors(mColorBlue, mColorRed, mColorYellow, mColorGreen);
        } else {
            setColors(null);
        }
    }

    @Override
    public void onInvocationProgress(float progress) {
        if (progress <= 1) {
            super.onInvocationProgress(progress);
        } else {
            float cornerLengthNormalized =
                    mGuide.getRegionWidth(PerimeterPathGuide.Region.BOTTOM_LEFT);
            float arcLengthNormalized = cornerLengthNormalized * MINIMUM_CORNER_RATIO / 2f;
            float lightLength = mGuide.getRegionWidth(PerimeterPathGuide.Region.BOTTOM) / 4f;
            float outerLightLength =
                    MathUtils.lerp(arcLengthNormalized, lightLength, 1 - (progress - 1));

            setLight(0, lightLength - outerLightLength, lightLength);
            setLight(1, lightLength, lightLength * 2);
            setLight(2, lightLength * 2, lightLength * 3);
            setLight(3, lightLength * 3, outerLightLength + lightLength * 3);
            setVisibility(VISIBLE);
        }
        invalidate();
    }

    @Override
    protected CornerPathRenderer createCornerPathRenderer(Context context) {
        return new PathSpecCornerPathRenderer(context);
    }
}
