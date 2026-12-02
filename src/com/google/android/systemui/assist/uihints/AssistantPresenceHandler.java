/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.internal.app.AssistUtils;
import com.android.systemui.dagger.SysUISingleton;

import java.util.HashSet;
import java.util.Set;

import javax.inject.Inject;

/** Tracks whether the Google app, and its next-generation assistant, is the current assistant. */
@SysUISingleton
public class AssistantPresenceHandler implements NgaMessageHandler.ConfigInfoListener {
    private static final String GSA_VOICE_INTERACTION_SERVICE =
            "com.google.android.googlequicksearchbox/"
                    + "com.google.android.voiceinteraction.GsaVoiceInteractionService";
    private static final String NGA_IS_ASSISTANT =
            "com.google.android.systemui.assist.uihints.NGA_IS_ASSISTANT";

    /** Notified when the assistant presence changes. */
    public interface AssistantPresenceChangeListener {
        void onAssistantPresenceChanged(boolean isGoogleAssistant, boolean isNgaAssistant);
    }

    private final Set<AssistantPresenceChangeListener> mAssistantPresenceChangeListeners =
            new HashSet<>();
    private final ContentResolver mContentResolver;
    private final AssistUtils mAssistUtils;

    private boolean mGoogleIsAssistant;
    private boolean mNgaIsAssistant;

    @Inject
    AssistantPresenceHandler(Context context, AssistUtils assistUtils) {
        mContentResolver = context.getContentResolver();
        mAssistUtils = assistUtils;
        mNgaIsAssistant = Settings.Secure.getInt(mContentResolver, NGA_IS_ASSISTANT, 0) != 0;
    }

    @Override
    public void onConfigInfo(NgaMessageHandler.ConfigInfo configInfo) {
        updateAssistantPresence(fetchIsGoogleAssistant(), configInfo.ngaIsAssistant);
    }

    /** Registers a listener for assistant presence changes. */
    public void registerAssistantPresenceChangeListener(AssistantPresenceChangeListener listener) {
        mAssistantPresenceChangeListeners.add(listener);
    }

    /** Re-reads the current assistant and notifies listeners if it changed. */
    public void requestAssistantPresenceUpdate() {
        updateAssistantPresence(fetchIsGoogleAssistant(), mNgaIsAssistant);
    }

    /** Returns whether the next-generation assistant is the current assistant. */
    public boolean isNgaAssistant() {
        return mNgaIsAssistant;
    }

    private void updateAssistantPresence(boolean isGoogleAssistant, boolean isNgaAssistant) {
        boolean ngaIsAssistant = isGoogleAssistant && isNgaAssistant;
        if (mGoogleIsAssistant == isGoogleAssistant && mNgaIsAssistant == ngaIsAssistant) {
            return;
        }

        mGoogleIsAssistant = isGoogleAssistant;
        mNgaIsAssistant = ngaIsAssistant;
        Settings.Secure.putInt(mContentResolver, NGA_IS_ASSISTANT, ngaIsAssistant ? 1 : 0);
        for (AssistantPresenceChangeListener listener : mAssistantPresenceChangeListeners) {
            listener.onAssistantPresenceChanged(mGoogleIsAssistant, mNgaIsAssistant);
        }
    }

    private boolean fetchIsGoogleAssistant() {
        ComponentName assistant = mAssistUtils.getAssistComponentForUser(UserHandle.USER_CURRENT);
        return assistant != null
                && GSA_VOICE_INTERACTION_SERVICE.equals(assistant.flattenToString());
    }
}
