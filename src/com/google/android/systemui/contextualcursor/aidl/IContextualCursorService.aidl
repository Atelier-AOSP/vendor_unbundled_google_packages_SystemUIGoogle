/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.aidl;

// ??? R8 stripped the method and parameter names; transaction 1 carries one int.
oneway interface IContextualCursorService {
    void updateIconStatus(int status);
}
