/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.setupwizard.deviceorigin;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.util.Log;

/** Reads what Setup Wizard recorded about the device the user set this one up from. */
public final class DeviceOrigin {
    private static final String TAG = "DeviceOrigin";
    private static final String UNKNOWN = "unknown";
    private static final String[] COLUMN_VALUE_ARRAY = {"value"};

    private DeviceOrigin() {}

    /** Setup Wizard's device origin provider. */
    public static final class Contract {
        public static final Uri CONTENT_URI =
                Uri.parse("content://com.google.android.setupwizard.deviceorigin");
        public static final Uri VALUE_URI = CONTENT_URI.buildUpon().appendPath("value").build();

        private Contract() {}
    }

    /** Returns the string value stored for {@code key}, or "unknown". */
    public static String getString(Context context, String key) {
        Cursor cursor = getCursorForKey(context, key);
        if (cursor == null) {
            return UNKNOWN;
        }
        try {
            return cursor.getString(0);
        } finally {
            closeQuietly(cursor);
        }
    }

    private static Cursor getCursorForKey(Context context, String key) {
        Cursor cursor =
                context.getContentResolver()
                        .query(
                                Contract.VALUE_URI.buildUpon().appendEncodedPath(key).build(),
                                COLUMN_VALUE_ARRAY,
                                "type=?",
                                new String[] {String.class.getName()},
                                null);
        if (cursor == null) {
            return null;
        }
        int count = cursor.getCount();
        if (count == 1) {
            cursor.moveToFirst();
            return cursor;
        }
        if (count == 0) {
            closeQuietly(cursor);
            return null;
        }
        Log.w(TAG, "Multiple values found for key=" + key);
        return null;
    }

    private static void closeQuietly(Cursor cursor) {
        try {
            cursor.close();
        } catch (Exception e) {
            // Ignored.
        }
    }
}
