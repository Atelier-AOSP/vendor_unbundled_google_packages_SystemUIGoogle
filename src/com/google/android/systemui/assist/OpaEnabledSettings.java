/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import android.content.ComponentName;
import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.internal.app.AssistUtils;
import com.android.systemui.util.Assert;

import javax.inject.Inject;
import javax.inject.Singleton;

@Singleton
public class OpaEnabledSettings {
    private static final String GSA_VOICE_INTERACTION_SERVICE =
            "com.google.android.googlequicksearchbox/"
                    + "com.google.android.voiceinteraction.GsaVoiceInteractionService";

    private final Context mContext;

    @Inject
    public OpaEnabledSettings(Context context) {
        mContext = context;
    }

    public boolean isAGSAAssistant() {
        Assert.isNotMainThread();
        ComponentName assistant =
                new AssistUtils(mContext).getAssistComponentForUser(UserHandle.USER_CURRENT);
        return assistant != null
                && GSA_VOICE_INTERACTION_SERVICE.equals(assistant.flattenToString());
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
