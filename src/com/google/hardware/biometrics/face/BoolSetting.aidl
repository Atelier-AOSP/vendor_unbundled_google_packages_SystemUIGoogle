/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

import com.google.hardware.biometrics.face.SettingMode;

@JavaDerive(equals=true, toString=true)
parcelable BoolSetting {
    SettingMode mode = SettingMode.UNSPECIFIED;
    boolean value;
}
