/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors.config;

import android.util.ArrayMap;
import android.util.Log;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Map;

/** Per-sensor calibration values, read as {@code key:value} lines. */
public final class SensorCalibration {
    private static final String TAG = "Elmyra/SensorCalibration";
    private static final String CALIBRATION_FILE = "/persist/sensors/elmyra/calibration.%d";

    private final Map<String, Float> mProperties = new ArrayMap<>();

    public SensorCalibration(InputStream inputStream) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                int separator = line.indexOf(':');
                if (separator == -1) {
                    continue;
                }
                String key = line.substring(0, separator);
                String value = line.substring(separator + 1);
                try {
                    mProperties.put(key.trim(), Float.parseFloat(value));
                } catch (NumberFormatException e) {
                    // Skip malformed values.
                }
            }
        } catch (IOException e) {
            Log.e(TAG, "Error reading calibration file", e);
        }
    }

    /** Returns the calibration of sensor {@code sensorId}, or null if it can't be read. */
    public static SensorCalibration getCalibration(int sensorId) {
        try {
            return new SensorCalibration(
                    new FileInputStream(String.format(CALIBRATION_FILE, sensorId)));
        } catch (FileNotFoundException e) {
            Log.e(TAG, "Could not find calibration file", e);
        } catch (SecurityException e) {
            Log.e(TAG, "Could not open calibration file", e);
        }
        return null;
    }

    public boolean contains(String key) {
        return mProperties.containsKey(key);
    }

    public float get(String key) {
        return mProperties.get(key);
    }
}
