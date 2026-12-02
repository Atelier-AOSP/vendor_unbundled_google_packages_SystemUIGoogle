/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors.config;

import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Range;

import com.android.systemui.DejankUtils;
import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.elmyra.UserContentObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import javax.inject.Inject;

/** Gesture sensitivity: the user setting plus the active adjustments. */
@SysUISingleton
public final class GestureConfiguration {
    private static final float DEFAULT_SENSITIVITY = 0.5f;
    private static final Range<Float> SENSITIVITY_RANGE = Range.create(0f, 1f);

    private final Context mContext;
    private final List<ScreenStateAdjustment> mAdjustments;
    private final Consumer<ScreenStateAdjustment> mAdjustmentCallback =
            adjustment -> onSensitivityChanged();
    private Listener mListener;
    private float mSensitivity;

    /** Notified when the gesture sensitivity changes. */
    public interface Listener {
        void onGestureConfigurationChanged(GestureConfiguration configuration);
    }

    @Inject
    public GestureConfiguration(Context context, Set<ScreenStateAdjustment> adjustments) {
        mContext = context;
        mAdjustments = new ArrayList<>(adjustments);
        mAdjustments.forEach(adjustment -> adjustment.setCallback(mAdjustmentCallback));
        new UserContentObserver(
                context,
                Settings.Secure.getUriFor(Settings.Secure.ASSIST_GESTURE_SENSITIVITY),
                uri -> onSensitivityChanged(),
                true);
        mSensitivity = getUserSensitivity();
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    /** Returns the user sensitivity with every adjustment applied. */
    public float getSensitivity() {
        float sensitivity = mSensitivity;
        for (int i = 0; i < mAdjustments.size(); i++) {
            sensitivity =
                    SENSITIVITY_RANGE.clamp(mAdjustments.get(i).adjustSensitivity(sensitivity));
        }
        return sensitivity;
    }

    private float getUserSensitivity() {
        float sensitivity =
                DejankUtils.whitelistIpcs(() ->
                        Settings.Secure.getFloatForUser(
                                mContext.getContentResolver(),
                                Settings.Secure.ASSIST_GESTURE_SENSITIVITY,
                                DEFAULT_SENSITIVITY,
                                UserHandle.USER_CURRENT));
        return SENSITIVITY_RANGE.contains(sensitivity) ? sensitivity : DEFAULT_SENSITIVITY;
    }

    private void onSensitivityChanged() {
        mSensitivity = getUserSensitivity();
        if (mListener != null) {
            mListener.onGestureConfigurationChanged(this);
        }
    }
}
