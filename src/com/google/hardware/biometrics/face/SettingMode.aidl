/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

// ??? Type name: stock inlines this enum's toString() into BoolSetting and
// FloatSetting, so only the enumerators survive.
@JavaDerive(toString=true)
@Backing(type="byte")
enum SettingMode {
    UNSPECIFIED = 0,
    SKIP = 1,
    UPDATE = 2,
}
