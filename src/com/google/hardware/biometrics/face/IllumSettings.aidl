/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

import com.google.hardware.biometrics.face.BoolSetting;
import com.google.hardware.biometrics.face.FloatSetting;

@JavaDerive(equals=true, toString=true)
parcelable IllumSettings {
    FloatSetting brightnessScaleFactor;
    BoolSetting permitDarkEnvironments;
    BoolSetting permitDoNotDisturb;
    BoolSetting permitBedtimeMode;
    BoolSetting permitDrivingMode;
}
