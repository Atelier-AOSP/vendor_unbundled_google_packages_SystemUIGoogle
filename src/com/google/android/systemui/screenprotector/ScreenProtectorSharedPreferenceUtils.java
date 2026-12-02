/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenprotector;

import android.content.Context;
import android.content.SharedPreferences;

/** Preferences shared by the screen protector notifier and its dialog. */
public final class ScreenProtectorSharedPreferenceUtils {
    static final String NOTIFICATION_ENABLED = "notification_enabled";
    static final String NOTIFICATION_RESPONSE = "notification_response";

    /** No response pending. */
    static final byte RESPONSE_NONE = -1;

    /** The dialog was dismissed without pressing a button. */
    static final byte RESPONSE_DISMISSED = 0;

    static final byte RESPONSE_GO_TO_SETTINGS = 2;
    static final byte RESPONSE_GOT_IT = 3;
    static final byte RESPONSE_DISABLE_NOTIFICATION = 4;

    private static final String SHARED_PREFERENCES_NAME = "screen_protector_shared_perf";

    private ScreenProtectorSharedPreferenceUtils() {}

    /** Returns the screen protector preferences. */
    public static SharedPreferences getSharedPreferences(Context context) {
        return context.getSharedPreferences(SHARED_PREFERENCES_NAME, Context.MODE_PRIVATE);
    }
}
