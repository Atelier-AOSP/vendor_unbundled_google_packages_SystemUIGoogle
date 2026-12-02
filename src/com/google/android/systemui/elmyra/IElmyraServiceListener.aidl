/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

oneway interface IElmyraServiceListener {
    void setListener(IBinder token, IBinder listener);

    void triggerAction();
}
