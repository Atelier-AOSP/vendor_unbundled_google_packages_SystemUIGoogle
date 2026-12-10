/*
 * SPDX-FileCopyrightText: 2019 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger;

import com.android.systemui.dagger.GlobalModule;
import com.android.systemui.dagger.GlobalRootComponent;
import com.android.wm.shell.dagger.WMComponent;

import dagger.Component;

import javax.inject.Singleton;

/** Root component for Dagger injection used in Google source. */
@Singleton
@Component(modules = {GlobalModule.class})
public interface SysUIGoogleGlobalRootComponent extends GlobalRootComponent {

    /** Builder for a SysUIGoogleGlobalRootComponent. */
    @Component.Builder
    interface Builder extends GlobalRootComponent.Builder {
        SysUIGoogleGlobalRootComponent build();
    }

    @Override
    WMComponent.Builder getWMComponentBuilder();

    /**
     * Builder for a {@link SysUIGoogleGlobalRootComponent}, which makes it a subcomponent of this
     * class.
     */
    @Override
    SysUIGoogleSysUIComponent.Builder getSysUIComponent();
}
