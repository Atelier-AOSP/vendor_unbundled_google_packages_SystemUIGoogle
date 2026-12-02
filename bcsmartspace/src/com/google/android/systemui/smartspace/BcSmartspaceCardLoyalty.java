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

public class BcSmartspaceCardLoyalty extends BcSmartspaceCardGenericImage {
    private static final String TAG = "BcSmartspaceCardLoyalty";

    public TextView mCardPromptView;
    public ImageView mLoyaltyProgramLogoView;
    public TextView mLoyaltyProgramNameView;

    public BcSmartspaceCardLoyalty(Context context) {
        super(context);
    }

    @Override
    public final void onFinishInflate() {
        super.onFinishInflate();
        mLoyaltyProgramLogoView = findViewById(R.id.loyalty_program_logo);
        mLoyaltyProgramNameView = findViewById(R.id.loyalty_program_name);
        mCardPromptView = findViewById(R.id.card_prompt);
    }

    @Override
    public final void resetUi() {
        super.resetUi();
        BcSmartspaceTemplateDataUtils.updateVisibility(mImageView, View.GONE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mLoyaltyProgramLogoView, View.GONE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mLoyaltyProgramNameView, View.GONE);
        BcSmartspaceTemplateDataUtils.updateVisibility(mCardPromptView, View.GONE);
    }

    @Override
    public final void setImageBitmap(Bitmap bitmap) {
        super.setImageBitmap(bitmap);
        mLoyaltyProgramLogoView.setImageBitmap(bitmap);
    }

    @Override
    public final boolean setSmartspaceActions(
            SmartspaceTarget target,
            BcSmartspaceDataPlugin.SmartspaceEventNotifier eventNotifier,
            BcSmartspaceCardLoggingInfo loggingInfo) {
        super.setSmartspaceActions(target, eventNotifier, loggingInfo);
        SmartspaceAction baseAction = target.getBaseAction();
        Bundle extras = baseAction == null ? null : baseAction.getExtras();
        if (extras == null) {
            return false;
        }
        boolean hasImage = extras.containsKey("imageBitmap");
        if (extras.containsKey("cardPrompt")) {
            if (mCardPromptView == null) {
                Log.w(TAG, "No card prompt view to update");
            } else {
                mCardPromptView.setText(extras.getString("cardPrompt"));
            }
            BcSmartspaceTemplateDataUtils.updateVisibility(mCardPromptView, View.VISIBLE);
            if (hasImage) {
                BcSmartspaceTemplateDataUtils.updateVisibility(mImageView, View.VISIBLE);
            }
            return true;
        }
        if (!extras.containsKey("loyaltyProgramName")) {
            if (hasImage) {
                BcSmartspaceTemplateDataUtils.updateVisibility(
                        mLoyaltyProgramLogoView, View.VISIBLE);
            }
            return hasImage;
        }
        if (mLoyaltyProgramNameView == null) {
            Log.w(TAG, "No loyalty program name view to update");
        } else {
            mLoyaltyProgramNameView.setText(extras.getString("loyaltyProgramName"));
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(mLoyaltyProgramNameView, View.VISIBLE);
        if (hasImage) {
            BcSmartspaceTemplateDataUtils.updateVisibility(mLoyaltyProgramLogoView, View.VISIBLE);
        }
        return true;
    }

    @Override
    public final void setTextColor(int color) {
        mLoyaltyProgramNameView.setTextColor(color);
        mCardPromptView.setTextColor(color);
    }

    public BcSmartspaceCardLoyalty(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
    }
}
