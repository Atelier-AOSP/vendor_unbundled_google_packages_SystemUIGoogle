/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.crossdeviceunlock.aidl;

import com.google.android.systemui.crossdeviceunlock.aidl.CrossDeviceUnlockMessage;

oneway interface ICrossDeviceUnlockMessageService {
    void updateCrossDeviceUnlockMessage(in CrossDeviceUnlockMessage message);
}
