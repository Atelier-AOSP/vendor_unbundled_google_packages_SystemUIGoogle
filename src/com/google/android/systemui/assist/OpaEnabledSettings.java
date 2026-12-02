/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import com.android.internal.app.AssistUtils;
import com.android.internal.widget.ILockSettings;
import com.android.systemui.util.Assert;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class OpaEnabledSettings {
    private static final String TAG = "OpaEnabledSettings";
    private static final String OPA_ELIGIBLE = "systemui.google.opa_enabled";
    private static final String OPA_USER_ENABLED = "systemui.google.opa_user_enabled";
    private static final String GSA_VOICE_INTERACTION_SERVICE =
            "com.google.android.googlequicksearchbox/"
                    + "com.google.android.voiceinteraction.GsaVoiceInteractionService";

    private final Context mContext;
    private final ILockSettings mLockSettings;

    @Inject
    public OpaEnabledSettings(Context context) {
        mContext = context;
        mLockSettings = ILockSettings.Stub.asInterface(ServiceManager.getService("lock_settings"));
    }

    public boolean isOpaEligible() {
        Assert.isNotMainThread();
        return Settings.Secure.getIntForUser(
                        mContext.getContentResolver(),
                        OPA_ELIGIBLE,
                        0,
                        ActivityManager.getCurrentUser())
                != 0;
    }

    public void setOpaEligible(boolean eligible) {
        Assert.isNotMainThread();
        Settings.Secure.putIntForUser(
                mContext.getContentResolver(),
                OPA_ELIGIBLE,
                eligible ? 1 : 0,
                ActivityManager.getCurrentUser());
    }

    public boolean isAGSAAssistant() {
        Assert.isNotMainThread();
        ComponentName assistant =
                new AssistUtils(mContext).getAssistComponentForUser(UserHandle.USER_CURRENT);
        return assistant != null
                && GSA_VOICE_INTERACTION_SERVICE.equals(assistant.flattenToString());
    }

    public boolean isOpaEnabled() {
        Assert.isNotMainThread();
        try {
            return mLockSettings.getBoolean(
                    OPA_USER_ENABLED, false, ActivityManager.getCurrentUser());
        } catch (RemoteException e) {
            Log.e(TAG, "isOpaEnabled RemoteException", e);
            return false;
        }
    }

    public void setOpaEnabled(boolean enabled) {
        Assert.isNotMainThread();
        try {
            mLockSettings.setBoolean(OPA_USER_ENABLED, enabled, ActivityManager.getCurrentUser());
        } catch (RemoteException e) {
            Log.e(TAG, "RemoteException on OPA_USER_ENABLED", e);
        }
    }

    /**
     * Returns whether long press home invokes the assistant, reading the search entrypoints setting
     * instead when the launcher overrides long press home.
     */
    public boolean isLongPressHomeEnabled(boolean searchAllEntrypoints) {
        Assert.isNotMainThread();
        int defaultRes =
                searchAllEntrypoints
                        ? com.android.internal.R.bool.config_searchAllEntrypointsEnabledDefault
                        : com.android.internal.R.bool.config_assistLongPressHomeEnabledDefault;
        int defaultValue = mContext.getResources().getBoolean(defaultRes) ? 1 : 0;
        String key =
                searchAllEntrypoints
                        ? Settings.Secure.SEARCH_ALL_ENTRYPOINTS_ENABLED
                        : Settings.Secure.ASSIST_LONG_PRESS_HOME_ENABLED;
        return Settings.Secure.getInt(mContext.getContentResolver(), key, defaultValue) != 0;
    }
}
