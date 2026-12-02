/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.CompositionSamplingListener;
import android.view.Display;
import android.view.SurfaceControl;

import androidx.annotation.Nullable;

import com.android.systemui.dagger.SysUISingleton;

import javax.inject.Inject;

/** Samples the median luma of the screen area behind the assistant UI. */
@SysUISingleton
public class LightnessProvider {

    /** Receives lightness samples on the main thread. */
    interface LightnessListener {
        void onLightnessUpdate(float medianLightness);
    }

    private final Handler mUiHandler = new Handler(Looper.getMainLooper());
    private final CompositionSamplingListener mColorMonitor =
            new CompositionSamplingListener(Runnable::run) {
                @Override
                public void onSampleCollected(float medianLuma) {
                    mUiHandler.post(() -> {
                        if (mListener != null && !mMuted) {
                            mListener.onLightnessUpdate(medianLuma);
                        }
                    });
                }
            };

    private boolean mIsMonitoringColor = false;
    private boolean mMuted = false;
    private LightnessListener mListener;

    @Inject
    LightnessProvider() {}

    void setListener(LightnessListener listener) {
        mListener = listener;
    }

    void setMuted(boolean muted) {
        mMuted = muted;
    }

    void enableColorMonitoring(
            boolean enable, @Nullable Rect samplingArea, @Nullable SurfaceControl stopLayer) {
        if (mIsMonitoringColor == enable) {
            return;
        }

        mIsMonitoringColor = enable;
        if (enable) {
            CompositionSamplingListener.register(
                    mColorMonitor, Display.DEFAULT_DISPLAY, stopLayer, samplingArea);
        } else {
            CompositionSamplingListener.unregister(mColorMonitor);
        }
    }
}
