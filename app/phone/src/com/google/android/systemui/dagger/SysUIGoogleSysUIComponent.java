/*
 * SPDX-FileCopyrightText: 2019 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger;

import com.android.systemui.bundle.aosp.PodModulePhoneAosp;
import com.android.systemui.bundle.core.PodModuleCore;
import com.android.systemui.bundle.legacy.PodModuleLegacy;
import com.android.systemui.bundle.phone.PodModulePhone;
import com.android.systemui.controls.dagger.StartControlsStartableModule;
import com.android.systemui.dagger.DefaultComponentBinder;
import com.android.systemui.dagger.DependencyProvider;
import com.android.systemui.dagger.SysUIComponent;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.SystemUICoreStartableModule;
import com.android.systemui.dagger.SystemUIModule;
import com.android.systemui.keyguard.CustomizationProvider;
import com.android.systemui.settings.MultiUserUtilsModule;
import com.android.systemui.statusbar.NotificationInsetsModule;
import com.android.systemui.statusbar.QsFrameTranslateModule;
import com.android.systemui.unfold.SysUIUnfoldModule;
import com.android.systemui.util.StartBinderLoggerModule;
import com.android.systemui.wallpapers.dagger.WallpaperModule;

import com.google.android.systemui.minmode.MinModeProvider;

import dagger.Subcomponent;

/** Dagger Subcomponent for Core SysUI used in Google source. */
@SysUISingleton
@Subcomponent(
        modules = {
            DefaultComponentBinder.class,
            DependencyProvider.class,
            MultiUserUtilsModule.class,
            NotificationInsetsModule.class,
            QsFrameTranslateModule.class,
            // Replaces ReferenceSystemUIModule
            SystemUIGoogleModule.class,
            // No ReferenceDisplayModule: SystemUIGooglePhoneModule binds the display subcomponent.
            StartControlsStartableModule.class,
            StartBinderLoggerModule.class,
            SystemUIModule.class,
            PodModuleCore.class,
            PodModuleLegacy.class,
            PodModulePhone.class,
            PodModulePhoneAosp.class,
            SystemUICoreStartableModule.class,
            SysUIUnfoldModule.class,
            WallpaperModule.class,
            // Google additions
            SystemUIGooglePhoneModule.class
        })
public interface SysUIGoogleSysUIComponent extends SysUIComponent {

    /** Builder for a SysUIGoogleSysUIComponent. */
    @SysUISingleton
    @Subcomponent.Builder
    interface Builder extends SysUIComponent.Builder {
        SysUIGoogleSysUIComponent build();
    }

    /** Member injection into the supplied argument. */
    void inject(CustomizationProvider customizationProvider);

    /** Member injection into the supplied argument. */
    void inject(MinModeProvider minModeProvider);
}
