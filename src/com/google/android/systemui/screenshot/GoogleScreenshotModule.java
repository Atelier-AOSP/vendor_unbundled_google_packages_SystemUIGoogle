/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot;

import android.app.appfunctions.AppFunctionManager;
import android.content.Context;
import android.os.Handler;
import android.provider.DeviceConfig;

import com.android.internal.config.sysui.SystemUiDeviceConfigFlags;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.screencapture.common.DrawableLoaderModule;
import com.android.systemui.screenshot.ScreenshotActionsProvider;
import com.android.systemui.screenshot.ScreenshotListener;
import com.android.systemui.screenshot.ScreenshotNotificationSmartActionsProvider;
import com.android.systemui.screenshot.ThumbnailObserver;
import com.android.systemui.util.DeviceConfigProxy;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;

import java.util.concurrent.Executor;

/** Replaces ReferenceScreenshotModule. */
@Module(includes = {DrawableLoaderModule.class})
public interface GoogleScreenshotModule {
    @Provides
    static ScreenshotNotificationSmartActionsProvider providesScrnshtNotifSmartActionsProvider(
            DeviceConfigProxy deviceConfigProxy,
            @Application Context context,
            @Background Executor backgroundExecutor,
            @Main Handler handler) {
        if (deviceConfigProxy.getBoolean(
                DeviceConfig.NAMESPACE_SYSTEMUI,
                SystemUiDeviceConfigFlags.ENABLE_SCREENSHOT_NOTIFICATION_SMART_ACTIONS,
                true)) {
            return new ScreenshotNotificationSmartActionsProviderGoogle(
                    context, backgroundExecutor, handler);
        }
        return new ScreenshotNotificationSmartActionsProvider();
    }

    @Binds
    ScreenshotActionsProvider.Factory bindScreenshotActionsProviderFactory(
            ScreenshotActionsProviderGoogle.Factory factory);

    @Binds
    ScreenshotListener bindScreenshotListener(ScreenshotListenerGoogle listener);

    @Provides
    @SysUISingleton
    static ThumbnailObserver providesThumbnailObserver() {
        return new ThumbnailObserverGoogle();
    }

    // ??? Stock inlined this provider; the name is lost.
    @Provides
    static AppFunctionManager provideAppFunctionManager(Context context) {
        return context.getSystemService(AppFunctionManager.class);
    }
}
