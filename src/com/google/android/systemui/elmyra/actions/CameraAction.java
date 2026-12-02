/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shade.ShadeController;

import com.google.android.systemui.elmyra.feedback.AssistInvocationEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;
import com.google.android.systemui.res.R;

import java.util.Collections;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Forwards the gesture to the camera app while it listens for it. */
@SysUISingleton
public final class CameraAction extends ServiceAction {
    private final String mCameraPackageName;
    private final ShadeController mShadeController;

    @Inject
    public CameraAction(
            @Application Context context,
            @Main Executor executor,
            ShadeController shadeController,
            AssistInvocationEffect assistInvocationEffect) {
        super(context, executor, Collections.singletonList(assistInvocationEffect));
        mCameraPackageName =
                context.getResources().getString(R.string.google_camera_app_package_name);
        mShadeController = shadeController;
    }

    @Override
    protected boolean checkSupportedCaller() {
        return isCallingPackage(mCameraPackageName);
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        mShadeController.cancelExpansionAndCollapseShade();
        super.onTrigger(detectionProperties);
    }
}
