/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

oneway interface IElmyraServiceGestureListener {
    void onGestureProgress(float progress, int stage);

    void onGestureDetected();
}
