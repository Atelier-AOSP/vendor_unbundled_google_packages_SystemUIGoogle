/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.launcher;

import com.google.android.systemui.qs.launcher.TileState;

interface ILauncherTileListener {
    void onTileUpdated(in TileState state);
}
