/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.titan;

import com.android.systemui.bundle.phone.PodModulePhone;
import com.android.systemui.controls.dagger.StartControlsStartableModule;
import com.android.systemui.dagger.DefaultComponentBinder;
import com.android.systemui.dagger.DependencyProvider;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.SystemUICoreStartableModule;
import com.android.systemui.dagger.SystemUIModule;
import com.android.systemui.notifications.intelligence.rules.ui.NotificationRulesDefaultModule;
import com.android.systemui.settings.MultiUserUtilsModule;
import com.android.systemui.statusbar.NotificationInsetsModule;
import com.android.systemui.statusbar.QsFrameTranslateModule;
import com.android.systemui.util.StartBinderLoggerModule;
import com.android.systemui.wallpapers.dagger.WallpaperModule;

import com.google.android.systemui.dagger.SysUIGoogleSysUIComponent;
import com.google.android.systemui.dagger.SystemUIGoogleModule;

import dagger.Subcomponent;

/**
 * Dagger Subcomponent for Core SysUI used in Google tablet source.
 *
 * <p>Extends {@link SysUIGoogleSysUIComponent} for its member injection methods. The modules follow
 * {@code ReferenceSysUIComponent}, as the phone component does.
 */
@SysUISingleton
@Subcomponent(
        modules = {
            DefaultComponentBinder.class,
            DependencyProvider.class,
            MultiUserUtilsModule.class,
            NotificationInsetsModule.class,
            NotificationRulesDefaultModule.class,
            QsFrameTranslateModule.class,
            // Replaces ReferenceSystemUIModule
            SystemUIGoogleModule.class,
            StartControlsStartableModule.class,
            StartBinderLoggerModule.class,
            SystemUIModule.class,
            PodModulePhone.class,
            SystemUICoreStartableModule.class,
            // No SysUIUnfoldModule: stock leaves out the unfold animations on the tablet.
            WallpaperModule.class,
            // Google additions
            SystemUITitanModule.class
        })
public interface TitanSysUIComponent extends SysUIGoogleSysUIComponent {

    /** Builder for a TitanSysUIComponent. */
    @SysUISingleton
    @Subcomponent.Builder
    interface Builder extends SysUIGoogleSysUIComponent.Builder {
        TitanSysUIComponent build();
    }
}
