/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors;

import android.content.Context;
import android.content.res.Resources;
import android.provider.Settings;
import android.util.Log;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.elmyra.proto.nano.ChassisProtos;
import com.google.android.systemui.elmyra.sensors.config.GestureConfiguration;
import com.google.android.systemui.elmyra.sensors.config.SensorCalibration;
import com.google.android.systemui.res.R;
import com.google.protobuf.nano.MessageNano;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import javax.inject.Inject;

/** Gesture sensor backed by the native libelmyra detector. */
@SysUISingleton
public class JNIGestureSensor implements GestureSensor {
    private static final String TAG = "Elmyra/JNIGestureSensor";
    private static final String DISABLE_SETTING = "com.google.android.systemui.elmyra.disable_jni";
    private static final int SENSOR_RATE = 20000;
    private static final String CALIBRATION_SENSITIVITY = "touch_2_sensitivity";

    private static boolean sLibraryLoaded;

    static {
        try {
            System.loadLibrary("elmyra");
            sLibraryLoaded = true;
        } catch (Throwable t) {
            Log.w(TAG, "Could not load JNI component: " + t);
            sLibraryLoaded = false;
        }
    }

    private final Context mContext;
    private final AssistGestureController mController;
    private final GestureConfiguration mGestureConfiguration;
    private final String mSensorStringType;
    private boolean mIsListening;
    private int mSensorCount;
    // Owned by the native layer.
    private long mNativeService;

    private final KeyguardUpdateMonitorCallback mKeyguardUpdateMonitorCallback =
            new KeyguardUpdateMonitorCallback() {
                private boolean mWasListening;

                @Override
                public void onFinishedGoingToSleep(int why) {
                    mController.onGestureProgress(0f);
                    mWasListening = isListening();
                    stopListening();
                }

                @Override
                public void onStartedWakingUp() {
                    mController.onGestureProgress(0f);
                    if (mWasListening) {
                        startListening();
                    }
                }
            };

    @Inject
    public JNIGestureSensor(
            Context context,
            GestureConfiguration gestureConfiguration,
            KeyguardUpdateMonitor keyguardUpdateMonitor) {
        mContext = context;
        mController = new AssistGestureController(context, this, gestureConfiguration, null);
        mSensorStringType =
                context.getResources().getString(R.string.elmyra_raw_sensor_string_type);
        mGestureConfiguration = gestureConfiguration;
        mGestureConfiguration.setListener(configuration -> updateConfiguration());
        keyguardUpdateMonitor.registerCallback(mKeyguardUpdateMonitorCallback);

        byte[] chassisAsset = getChassisAsset(context);
        if (chassisAsset == null || chassisAsset.length == 0) {
            return;
        }
        try {
            ChassisProtos.Chassis chassis = new ChassisProtos.Chassis();
            MessageNano.mergeFrom(chassis, chassisAsset);
            mSensorCount = chassis.sensors.length;
            for (int i = 0; i < mSensorCount; i++) {
                SensorCalibration calibration = SensorCalibration.getCalibration(i);
                if (calibration == null || !calibration.contains(CALIBRATION_SENSITIVITY)) {
                    Log.w(TAG, "Error reading calibration for sensor " + i);
                } else {
                    chassis.sensors[i].sensitivity = 1f / calibration.get(CALIBRATION_SENSITIVITY);
                }
            }
            // Stock passes the raw asset, so the calibrated chassis above goes unused.
            createNativeService(chassisAsset);
        } catch (Exception e) {
            Log.e(TAG, "Error reading chassis file", e);
            mSensorCount = 0;
        }
    }

    /** Returns whether the native detector and a chassis description are available. */
    public static boolean isAvailable(Context context) {
        if (Settings.Secure.getInt(context.getContentResolver(), DISABLE_SETTING, 0) == 1) {
            return false;
        }
        if (!sLibraryLoaded) {
            return false;
        }
        byte[] chassisAsset = getChassisAsset(context);
        return chassisAsset != null && chassisAsset.length != 0;
    }

    @Override
    public boolean isListening() {
        return mIsListening;
    }

    @Override
    public void setGestureListener(GestureSensor.Listener listener) {
        mController.setGestureListener(listener);
    }

    @Override
    public void startListening() {
        if (!mIsListening && startListeningNative(mSensorStringType, SENSOR_RATE)) {
            updateConfiguration();
            mIsListening = true;
        }
    }

    @Override
    public void stopListening() {
        if (mIsListening) {
            stopListeningNative();
            mIsListening = false;
        }
    }

    @Override
    protected void finalize() throws Throwable {
        super.finalize();
        destroyNativeService();
    }

    private void updateConfiguration() {
        // Empty in stock: the sensitivity is not passed to the native detector.
    }

    // Called from the native detector.
    private void onGestureDetected() {
        mController.onGestureDetected(null);
    }

    // Called from the native detector.
    private void onGestureProgress(float progress) {
        mController.onGestureProgress(progress);
    }

    private static byte[] getChassisAsset(Context context) {
        try {
            return readAllBytes(context.getResources().openRawResource(R.raw.elmyra_chassis));
        } catch (Resources.NotFoundException | IOException e) {
            Log.e(TAG, "Could not load chassis resource", e);
            return null;
        }
    }

    private static byte[] readAllBytes(InputStream inputStream) throws IOException {
        int capacity = 1024;
        byte[] buffer = new byte[capacity];
        int length = 0;
        while (true) {
            int read = inputStream.read(buffer, length, capacity - length);
            if (read > 0) {
                length += read;
            } else if (read < 0) {
                break;
            } else {
                capacity <<= 1;
                buffer = Arrays.copyOf(buffer, capacity);
            }
        }
        return capacity == length ? buffer : Arrays.copyOf(buffer, length);
    }

    private native boolean createNativeService(byte[] chassis);

    private native void destroyNativeService();

    private native boolean setGestureDetector(byte[] detector);

    private native boolean startListeningNative(String sensorType, int sensorRate);

    private native void stopListeningNative();
}
