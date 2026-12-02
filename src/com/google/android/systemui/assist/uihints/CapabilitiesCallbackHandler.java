/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.android.systemui.dagger.SysUISingleton;

import java.util.ArrayList;

import javax.inject.Inject;

/** Tells the assistant which UI hint actions and keys this SystemUI handles. */
@SysUISingleton
public class CapabilitiesCallbackHandler implements NgaMessageHandler.ConfigInfoListener {
    private static final String TAG = "CapabilitiesCallbackHandler";
    private static final String EXTRA_CAPABILITIES = "capabilities";

    private final Context mContext;

    @Inject
    CapabilitiesCallbackHandler(Context context) {
        mContext = context;
    }

    @Override
    public void onConfigInfo(NgaMessageHandler.ConfigInfo configInfo) {
        if (configInfo.capabilitiesCallback == null) {
            return;
        }

        Intent intent = new Intent();
        ArrayList<CharSequence> capabilities = new ArrayList<>();
        capabilities.add(
                NgaMessageHandler.ACTION_CONFIG + "/" + NgaMessageHandler.KEY_NGA_IS_ASSISTANT);
        capabilities.add(
                NgaMessageHandler.ACTION_CONFIG
                        + "/"
                        + NgaMessageHandler.KEY_CAPABILITIES_CALLBACK);
        capabilities.add(NgaMessageHandler.ACTION_GO_BACK);
        capabilities.add(NgaMessageHandler.ACTION_SWIPE + "/" + NgaMessageHandler.KEY_SWIPE_ACTION);
        capabilities.add(
                NgaMessageHandler.ACTION_GESTURE_NAV_BAR_VISIBLE
                        + "/"
                        + NgaMessageHandler.KEY_VISIBLE);
        intent.putCharSequenceArrayListExtra(EXTRA_CAPABILITIES, capabilities);
        try {
            configInfo.capabilitiesCallback.send(mContext, 0, intent);
        } catch (PendingIntent.CanceledException e) {
            Log.e(TAG, "Pending intent canceled", e);
        }
    }
}
