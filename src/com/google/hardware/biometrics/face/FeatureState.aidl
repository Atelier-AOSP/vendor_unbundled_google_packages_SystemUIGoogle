/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

@JavaDerive(toString=true)
@Backing(type="byte")
enum FeatureState {
    UNKNOWN = 0,
    ENABLED = 1,
    DISABLED = 2,
}
