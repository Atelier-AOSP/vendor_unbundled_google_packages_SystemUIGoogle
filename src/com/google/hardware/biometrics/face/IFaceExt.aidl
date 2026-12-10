/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

import com.google.hardware.biometrics.face.FaceSettings;
import com.google.hardware.biometrics.face.FeatureState;
import com.google.hardware.biometrics.face.IBlockingUi;
import com.google.hardware.biometrics.face.IUi;

// ??? Stock SystemUIGoogle keeps only registerUi (transaction 1). The face HAL
// names a memfd "IFaceExt.FACE_HAL_SETTINGS", which hints at further methods
// that no binary keeps.
interface IFaceExt {
    // SystemUI leaves blockingUi, ui and settings null, which an NDK reader only
    // accepts from @nullable fields.
    @JavaDerive(equals=true, toString=true)
    parcelable RegisterUiArgs {
        @nullable IBlockingUi blockingUi;
        @nullable IUi ui;
        FeatureState drivingState = FeatureState.UNKNOWN;
        FeatureState dndState = FeatureState.UNKNOWN;
        FeatureState bedtimeState = FeatureState.UNKNOWN;
        FeatureState colorInversionState = FeatureState.UNKNOWN;
        FeatureState nightLightState = FeatureState.UNKNOWN;
        FeatureState grayscaleState = FeatureState.UNKNOWN;
        FeatureState a11yBlockedState = FeatureState.UNKNOWN;
        @nullable FaceSettings settings;
    }

    interface IRegisterUiCb {
        @JavaDerive(equals=true, toString=true)
        parcelable FinishResponse {}

        // ??? Parameter name: no stock binary keeps it.
        oneway void onFinish(in FinishResponse response);
    }

    // ??? Parameter names: no stock binary keeps them.
    oneway void registerUi(in RegisterUiArgs args, IRegisterUiCb callback);
}
