/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.phone;

import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.UserHandle;

import com.android.systemui.broadcast.BroadcastDispatcher;
import com.android.systemui.broadcast.BroadcastSender;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.UiBackground;
import com.android.systemui.settings.UserTracker;
import com.android.systemui.statusbar.notification.collection.NotificationEntry;
import com.android.systemui.statusbar.notification.collection.notifcollection.CommonNotifCollection;
import com.android.systemui.statusbar.notification.collection.notifcollection.NotifCollectionListener;

import com.google.common.collect.Sets;

import java.util.HashSet;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Sends the color of new notifications to the Pixel live wallpapers that react to them. */
public class WallpaperNotifier {
    private static final String ACTION_NOTIFICATION_RECEIVED =
            "com.breel.wallpapers.NOTIFICATION_RECEIVED";
    private static final String PERMISSION_NOTIFICATIONS = "com.breel.wallpapers.notifications";
    private static final String EXTRA_NOTIFICATION_COLOR = "notification_color";

    private static final String[] NOTIFYABLE_WALLPAPERS = {
        "com.breel.wallpapers.imprint",
        "com.breel.wallpapers18.tactile",
        "com.breel.wallpapers18.delight",
        "com.breel.wallpapers18.miniman",
        "com.google.pixel.livewallpaper.imprint",
        "com.google.pixel.livewallpaper.tactile",
        "com.google.pixel.livewallpaper.delight",
        "com.google.pixel.livewallpaper.miniman",
    };
    private static final HashSet<String> NOTIFYABLE_PACKAGES =
            Sets.newHashSet(
                    "com.breel.wallpapers",
                    "com.breel.wallpapers18",
                    "com.google.pixel.livewallpaper");

    private final Context mContext;
    private final CommonNotifCollection mNotifCollection;
    private final BroadcastSender mBroadcastSender;
    private final UserTracker mUserTracker;
    private final BroadcastDispatcher mBroadcastDispatcher;
    private final Executor mUiBgExecutor;
    private final Executor mBgExecutor;

    private boolean mShouldBroadcastNotifications;
    private String mWallpaperPackage;

    private final NotifCollectionListener mNotifListener =
            new NotifCollectionListener() {
                @Override
                public void onEntryAdded(NotificationEntry entry) {
                    boolean isSystemUser = mUserTracker.getUserId() == UserHandle.USER_SYSTEM;
                    if (mShouldBroadcastNotifications && isSystemUser) {
                        Intent intent = new Intent();
                        intent.setPackage(mWallpaperPackage);
                        intent.setAction(ACTION_NOTIFICATION_RECEIVED);
                        intent.putExtra(
                                EXTRA_NOTIFICATION_COLOR, entry.getSbn().getNotification().color);
                        mBroadcastSender.sendBroadcast(intent, PERMISSION_NOTIFICATIONS);
                    }
                }
            };

    private final BroadcastReceiver mWallpaperChangedReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent.getAction().equals(Intent.ACTION_WALLPAPER_CHANGED)) {
                        mUiBgExecutor.execute(() -> checkNotificationBroadcastSupport());
                    }
                }
            };

    @Inject
    public WallpaperNotifier(
            Context context,
            CommonNotifCollection notifCollection,
            BroadcastSender broadcastSender,
            UserTracker userTracker,
            BroadcastDispatcher broadcastDispatcher,
            @UiBackground Executor uiBgExecutor,
            @Background Executor bgExecutor) {
        mContext = context;
        mNotifCollection = notifCollection;
        mBroadcastSender = broadcastSender;
        mUserTracker = userTracker;
        mBroadcastDispatcher = broadcastDispatcher;
        mUiBgExecutor = uiBgExecutor;
        mBgExecutor = bgExecutor;
    }

    /** Starts listening to notifications and wallpaper changes. */
    public void attach() {
        mNotifCollection.addCollectionListener(mNotifListener);
        mBroadcastDispatcher.registerReceiver(
                mWallpaperChangedReceiver,
                new IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
                mBgExecutor);
        mBgExecutor.execute(() -> checkNotificationBroadcastSupport());
    }

    private void checkNotificationBroadcastSupport() {
        mShouldBroadcastNotifications = false;
        WallpaperManager wallpaperManager = mContext.getSystemService(WallpaperManager.class);
        if (wallpaperManager == null) {
            return;
        }
        WallpaperInfo wallpaperInfo = wallpaperManager.getWallpaperInfo();
        if (wallpaperInfo == null) {
            return;
        }
        ComponentName component = wallpaperInfo.getComponent();
        String packageName = component.getPackageName();
        if (!NOTIFYABLE_PACKAGES.contains(packageName)) {
            return;
        }
        mWallpaperPackage = packageName;
        String className = component.getClassName();
        for (String wallpaper : NOTIFYABLE_WALLPAPERS) {
            if (className.startsWith(wallpaper)) {
                mShouldBroadcastNotifications = true;
                return;
            }
        }
    }
}
