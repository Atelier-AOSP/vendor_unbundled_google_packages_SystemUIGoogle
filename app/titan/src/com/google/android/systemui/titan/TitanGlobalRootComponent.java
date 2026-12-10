/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.titan;

import com.android.systemui.dagger.GlobalModule;
import com.android.systemui.dagger.GlobalRootComponent;
import com.android.wm.shell.dagger.WMComponent;

import dagger.Component;

import javax.inject.Singleton;

/** Root component for Dagger injection used in Google tablet source. */
@Singleton
@Component(modules = {GlobalModule.class})
public interface TitanGlobalRootComponent extends GlobalRootComponent {

    /** Builder for a TitanGlobalRootComponent. */
    @Component.Builder
    interface Builder extends GlobalRootComponent.Builder {
        TitanGlobalRootComponent build();
    }

    @Override
    WMComponent.Builder getWMComponentBuilder();

    /** Builder for a {@link TitanSysUIComponent}, which makes it a subcomponent of this class. */
    @Override
    TitanSysUIComponent.Builder getSysUIComponent();
}
