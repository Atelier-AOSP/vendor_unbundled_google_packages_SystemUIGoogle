/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

import com.google.hardware.biometrics.face.IllumSettings;

@JavaDerive(equals=true, toString=true)
parcelable FaceSettings {
    IllumSettings illum;
}
