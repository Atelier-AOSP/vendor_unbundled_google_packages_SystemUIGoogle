/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.feedback;

import android.content.res.Resources;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

import com.android.systemui.dagger.qualifiers.Main;

import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.Optional;

import javax.inject.Inject;

/** Vibrates when the gesture primes and when it triggers. */
public final class HapticClick implements FeedbackEffect {
    // Stock names this "touch" but uses USAGE_PHYSICAL_EMULATION.
    private static final VibrationAttributes TOUCH_VIBRATION_ATTRIBUTES =
            new VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_PHYSICAL_EMULATION)
                    .build();

    private final Optional<Vibrator> mVibratorOptional;
    private final VibrationEffect mProgressVibrationEffect;
    private final VibrationEffect mResolveVibrationEffect;
    private int mLastGestureStage;

    @Inject
    public HapticClick(@Main Resources resources, Optional<Vibrator> vibratorOptional) {
        mVibratorOptional = vibratorOptional;
        mResolveVibrationEffect = VibrationEffect.get(VibrationEffect.EFFECT_CLICK);
        mProgressVibrationEffect = VibrationEffect.get(VibrationEffect.EFFECT_HEAVY_CLICK);
        mVibratorOptional.ifPresent(vibrator -> {
            try {
                vibrator.setAlwaysOnEffect(
                        resources.getInteger(R.integer.elmyra_progress_always_on_vibration),
                        mProgressVibrationEffect,
                        TOUCH_VIBRATION_ATTRIBUTES);
            } catch (Resources.NotFoundException e) {
                // No always-on id: stock leaves the integer @null.
            }
            try {
                vibrator.setAlwaysOnEffect(
                        resources.getInteger(R.integer.elmyra_resolve_always_on_vibration),
                        mResolveVibrationEffect,
                        TOUCH_VIBRATION_ATTRIBUTES);
            } catch (Resources.NotFoundException e) {
                // No always-on id: stock leaves the integer @null.
            }
        });
    }

    @Override
    public void onProgress(float progress, int stage) {
        if (mLastGestureStage != GestureSensor.STAGE_PRIMED
                && stage == GestureSensor.STAGE_PRIMED) {
            mVibratorOptional.ifPresent(vibrator ->
                    vibrator.vibrate(mProgressVibrationEffect, TOUCH_VIBRATION_ATTRIBUTES));
        }
        mLastGestureStage = stage;
    }

    @Override
    public void onRelease() {}

    @Override
    public void onResolve(GestureSensor.DetectionProperties detectionProperties) {
        if (detectionProperties == null || !detectionProperties.isHapticConsumed()) {
            mVibratorOptional.ifPresent(vibrator ->
                    vibrator.vibrate(mResolveVibrationEffect, TOUCH_VIBRATION_ATTRIBUTES));
        }
    }
}
