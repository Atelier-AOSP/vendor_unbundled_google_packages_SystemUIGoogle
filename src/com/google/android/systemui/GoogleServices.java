/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui;

import android.content.Context;

import com.android.systemui.Dumpable;
import com.android.systemui.VendorServices;
import com.android.systemui.dagger.SysUISingleton;
import com.android.wm.shell.sysui.ShellInterface;

import com.google.android.systemui.autorotate.AutorotateDataService;
import com.google.android.systemui.columbus.legacy.ColumbusServiceWrapper;
import com.google.android.systemui.input.TouchContextService;
import com.google.android.systemui.res.R;
import com.google.android.systemui.screenprotector.ScreenProtectorNotifierService;

import dagger.Lazy;

import java.io.PrintWriter;
import java.util.ArrayList;

import javax.inject.Inject;

@SysUISingleton
public class GoogleServices extends VendorServices {
    private static final String FEATURE_QUICK_TAP = "com.google.android.feature.QUICK_TAP";

    private final Context mContext;
    private final Lazy<ColumbusServiceWrapper> mColumbusStarter;
    private final AutorotateDataService mAutorotateDataService;
    private final ShellInterface mShellInterface;
    private final ArrayList<Object> mServices = new ArrayList<>();

    @Inject
    public GoogleServices(
            Context context,
            Lazy<ColumbusServiceWrapper> columbusStarter,
            AutorotateDataService autorotateDataService,
            ShellInterface shellInterface) {
        mContext = context;
        mColumbusStarter = columbusStarter;
        mAutorotateDataService = autorotateDataService;
        mShellInterface = shellInterface;
    }

    @Override
    public void start() {
        mAutorotateDataService.init();
        addService(mAutorotateDataService);

        if (mContext.getPackageManager().hasSystemFeature(FEATURE_QUICK_TAP)) {
            addService(mColumbusStarter.get());
        }

        if (mContext.getResources()
                .getBoolean(R.bool.config_screen_protector_notification_enabled)) {
            addService(new ScreenProtectorNotifierService(mContext));
        }

        if (mContext.getResources().getBoolean(R.bool.config_touch_context_enabled)) {
            addService(new TouchContextService(mContext, mShellInterface));
        }
    }

    @Override
    public void dump(PrintWriter pw, String[] args) {
        for (int i = 0; i < mServices.size(); i++) {
            if (mServices.get(i) instanceof Dumpable) {
                ((Dumpable) mServices.get(i)).dump(pw, args);
            }
        }
    }

    private void addService(Object service) {
        if (service != null) {
            mServices.add(service);
        }
    }
}
