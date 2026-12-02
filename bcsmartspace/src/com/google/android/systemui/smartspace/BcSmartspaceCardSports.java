/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace;

import android.app.smartspace.SmartspaceAction;
import android.app.smartspace.SmartspaceTarget;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.android.systemui.bcsmartspace.R;
import com.android.systemui.plugins.BcSmartspaceDataPlugin;

import com.google.android.systemui.smartspace.logging.BcSmartspaceCardLoggingInfo;

public class BcSmartspaceCardSports extends BcSmartspaceCardSecondary {
    private static final String TAG = "BcSmartspaceCardSports";

    public ImageView mFirstCompetitorLogo;
    public TextView mFirstCompetitorScore;
    public ImageView mSecondCompetitorLogo;
    public TextView mSecondCompetitorScore;
    public TextView mSummaryView;

    public BcSmartspaceCardSports(Context context) {
        super(context);
    }

    @Override
    public final void onFinishInflate() {
        super.onFinishInflate();
        mSummaryView = findViewById(R.id.match_time_summary);
        mFirstCompetitorScore = findViewById(R.id.first_competitor_score);
        mSecondCompetitorScore = findViewById(R.id.second_competitor_score);
        mFirstCompetitorLogo = findViewById(R.id.first_competitor_logo);
        mSecondCompetitorLogo = findViewById(R.id.second_competitor_logo);
    }

    @Override
    public final void resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(mSummaryView, View.INVISIBLE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mFirstCompetitorScore, View.INVISIBLE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mSecondCompetitorScore, View.INVISIBLE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mFirstCompetitorLogo, View.INVISIBLE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mSecondCompetitorLogo, View.INVISIBLE);
    }

    @Override
    public final boolean setSmartspaceActions(
            SmartspaceTarget target,
            BcSmartspaceDataPlugin.SmartspaceEventNotifier eventNotifier,
            BcSmartspaceCardLoggingInfo loggingInfo) {
        SmartspaceAction baseAction = target.getBaseAction();
        Bundle extras = baseAction == null ? null : baseAction.getExtras();
        if (extras == null) {
            return false;
        }
        boolean updated = false;
        if (extras.containsKey("matchTimeSummary")) {
            if (mSummaryView == null) {
                Log.w(TAG, "No match time summary view to update");
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(mSummaryView, View.VISIBLE);
                mSummaryView.setText(extras.getString("matchTimeSummary"));
            }
            updated = true;
        }
        // The score warnings say "logo" on stock too.
        if (extras.containsKey("firstCompetitorScore")) {
            if (mFirstCompetitorScore == null) {
                Log.w(TAG, "No first competitor logo view to update");
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(mFirstCompetitorScore, View.VISIBLE);
                mFirstCompetitorScore.setText(extras.getString("firstCompetitorScore"));
            }
            updated = true;
        }
        if (extras.containsKey("secondCompetitorScore")) {
            if (mSecondCompetitorScore == null) {
                Log.w(TAG, "No second competitor logo view to update");
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(
                        mSecondCompetitorScore, View.VISIBLE);
                mSecondCompetitorScore.setText(extras.getString("secondCompetitorScore"));
            }
            updated = true;
        }
        if (extras.containsKey("firstCompetitorLogo")) {
            if (mFirstCompetitorLogo == null) {
                Log.w(TAG, "No first competitor logo view to update");
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(mFirstCompetitorLogo, View.VISIBLE);
                mFirstCompetitorLogo.setImageBitmap((Bitmap) extras.get("firstCompetitorLogo"));
            }
            updated = true;
        }
        if (extras.containsKey("secondCompetitorLogo")) {
            if (mSecondCompetitorLogo == null) {
                Log.w(TAG, "No second competitor logo view to update");
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(mSecondCompetitorLogo, View.VISIBLE);
                mSecondCompetitorLogo.setImageBitmap((Bitmap) extras.get("secondCompetitorLogo"));
            }
            updated = true;
        }
        return updated;
    }

    @Override
    public final void setTextColor(int color) {
        mSummaryView.setTextColor(color);
        mFirstCompetitorScore.setTextColor(color);
        mSecondCompetitorScore.setTextColor(color);
    }

    public BcSmartspaceCardSports(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
    }
}
