/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock;

import android.util.Log;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.SystemUser;
import com.android.systemui.shared.condition.Monitor;
import com.android.systemui.util.condition.ConditionalCoreStartable;

import com.google.android.systemui.communal.dock.dagger.DockModule;

import dagger.Lazy;

import javax.inject.Inject;
import javax.inject.Named;

/** Sets up the dock callbacks and their conditions once the system user process is ready. */
@SysUISingleton
public class DockMonitor extends ConditionalCoreStartable {
    private static final String TAG = "DockMonitor";

    private final Lazy<Monitor> mMonitorFetcher;

    @Inject
    public DockMonitor(
            @Named(DockModule.DOCK_CONDITIONS_MONITOR) Lazy<Monitor> monitorFetcher,
            @SystemUser Monitor monitor) {
        super(monitor);
        mMonitorFetcher = monitorFetcher;
    }

    @Override
    protected void onStart() {
        Log.d(TAG, "started");
        mMonitorFetcher.get();
    }
}
