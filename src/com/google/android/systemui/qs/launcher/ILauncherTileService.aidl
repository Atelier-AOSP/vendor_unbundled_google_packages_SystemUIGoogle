/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.launcher;

import com.google.android.systemui.qs.launcher.ILauncherTileListener;

interface ILauncherTileService {
    void addTileListener(String tileSpec, ILauncherTileListener listener);
    void clearTileListeners(String tileSpec);
    void handleClick(String tileSpec);
    void handleLongClick(String tileSpec);
    void handleSecondaryClick(String tileSpec);
}
