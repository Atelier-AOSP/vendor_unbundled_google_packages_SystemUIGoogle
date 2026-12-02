/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui;

import android.content.Context;
import android.content.om.IOverlayManager;
import android.content.om.OverlayInfo;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import com.android.systemui.CoreStartable;
import com.android.systemui.dagger.qualifiers.Application;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.settings.GlobalSettings;

import java.util.List;

import javax.inject.Inject;

/**
 * Applies the display cutout emulation overlay requested through a Global setting, once per
 * configuration version.
 *
 * <p>The setting holds {@code <version>:<overlay package>}; an empty package disables every
 * emulation overlay.
 */
public class DisplayCutoutEmulationAdapter implements CoreStartable {
    private static final String TAG = "CutoutEmulationAdapter";

    private static final String EMULATION_OVERLAY_PREFIX =
            "com.android.internal.display.cutout.emulation";
    private static final String CONFIG_SETTING =
            "com.google.android.systemui.display_cutout_emulation";
    private static final String PREFERENCES_KEY_VERSION = CONFIG_SETTING + ".VERSION";

    private final Context mContext;
    private final IOverlayManager mOverlayManager;
    private final ContentObserver mObserver;

    // Stock injects globalSettings but never reads it.
    @Inject
    public DisplayCutoutEmulationAdapter(
            @Application Context context, @Main Handler handler, GlobalSettings globalSettings) {
        mContext = context;
        mOverlayManager =
                IOverlayManager.Stub.asInterface(
                        ServiceManager.getService(Context.OVERLAY_SERVICE));
        mObserver =
                new ContentObserver(handler) {
                    @Override
                    public void onChange(boolean selfChange) {
                        update();
                    }
                };
    }

    @Override
    public void start() {
        mContext.getContentResolver()
                .registerContentObserver(
                        Settings.Global.getUriFor(CONFIG_SETTING),
                        false,
                        mObserver,
                        UserHandle.USER_SYSTEM);
        update();
    }

    private void update() {
        String setting =
                Settings.Global.getStringForUser(
                        mContext.getContentResolver(), CONFIG_SETTING, UserHandle.USER_SYSTEM);
        if (setting == null) {
            return;
        }

        String[] split = setting.split(":", 2);
        int targetVersion;
        String overlayPackage;
        try {
            targetVersion = Integer.parseInt(split[0]);
            overlayPackage = split[1];
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            Log.e(TAG, "Invalid configuration: " + setting, e);
            return;
        }
        if (targetVersion <= getCurrentVersion()) {
            return;
        }
        if (!overlayPackage.isEmpty() && !overlayPackage.startsWith(EMULATION_OVERLAY_PREFIX)) {
            Log.e(TAG, "Invalid overlay prefix: " + setting);
            return;
        }
        setEmulationOverlay(overlayPackage);
        setCurrentVersion(targetVersion);
    }

    private void setEmulationOverlay(String overlayPackage) {
        OverlayInfo[] overlays = getOverlayInfos();
        String enabledOverlay = null;
        for (OverlayInfo overlay : overlays) {
            if (overlay.isEnabled()) {
                enabledOverlay = overlay.packageName;
            }
        }
        if ((TextUtils.isEmpty(overlayPackage) && TextUtils.isEmpty(enabledOverlay))
                || TextUtils.equals(overlayPackage, enabledOverlay)) {
            return;
        }

        for (OverlayInfo overlay : overlays) {
            boolean enabled = overlay.isEnabled();
            boolean shouldBeEnabled = TextUtils.equals(overlay.packageName, overlayPackage);
            if (enabled != shouldBeEnabled) {
                try {
                    mOverlayManager.setEnabled(
                            overlay.packageName, shouldBeEnabled, UserHandle.USER_SYSTEM);
                } catch (RemoteException e) {
                    throw e.rethrowFromSystemServer();
                }
            }
        }
    }

    private int getCurrentVersion() {
        return PreferenceManager.getDefaultSharedPreferences(mContext)
                .getInt(PREFERENCES_KEY_VERSION, -1);
    }

    private void setCurrentVersion(int version) {
        PreferenceManager.getDefaultSharedPreferences(mContext)
                .edit()
                .putInt(PREFERENCES_KEY_VERSION, version)
                .apply();
    }

    private OverlayInfo[] getOverlayInfos() {
        try {
            List<OverlayInfo> overlays =
                    mOverlayManager.getOverlayInfosForTarget("android", UserHandle.USER_SYSTEM);
            for (int i = overlays.size() - 1; i >= 0; i--) {
                if (!overlays.get(i).packageName.startsWith(EMULATION_OVERLAY_PREFIX)) {
                    overlays.remove(i);
                }
            }
            return overlays.toArray(new OverlayInfo[overlays.size()]);
        } catch (RemoteException e) {
            throw e.rethrowFromSystemServer();
        }
    }
}
