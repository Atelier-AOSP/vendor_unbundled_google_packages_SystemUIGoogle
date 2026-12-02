/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

// Transaction codes match stock: registerGestureListener 1, triggerAction 2,
// registerServiceListener 3. R8 kept only the last name; the others are reconstructed.
oneway interface IElmyraService {
    void registerGestureListener(IBinder token, IBinder listener);

    void triggerAction();

    void registerServiceListener(IBinder token, IBinder listener);
}
