/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.autorotate;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.provider.DeviceConfig;
import android.view.Surface;

import com.android.internal.util.LatencyTracker;
import com.android.systemui.broadcast.BroadcastDispatcher;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.util.DeviceConfigProxy;
import com.android.systemui.util.concurrency.DelayableExecutor;

import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/**
 * Logs device rotations, rotation pre-indications and the raw sensor data around them, as enabled
 * by the window_manager DeviceConfig flags.
 */
public class AutorotateDataService {
    private static final String KEY_LOG_RAW_SENSOR_DATA = "log_raw_sensor_data";
    private static final String KEY_LOG_ROTATION_PREINDICATION = "log_rotation_preindication";

    // ??? Vendor sensor types of the Pixel sensor HAL; names not found.
    private static final int TYPE_DEVICE_ORIENTATION_DEBUG = 65548;
    private static final int TYPE_DEVICE_ORIENTATION_PREINDICATION = 65553;

    private static final int SENSOR_DATA_SIZE = 600;
    // Sensor data after the rotation is part of the snapshot, so wait before reporting it.
    private static final long DATA_READY_DELAY_MS = 2300;

    private final Context mContext;
    private final SensorManager mSensorManager;
    private final DataLogger mSensorDataLogger;
    private final BroadcastDispatcher mBroadcastDispatcher;
    private final DeviceConfigProxy mDeviceConfig;
    private final DelayableExecutor mMainExecutor;
    private final SensorListener mSensorListener = new SensorListener();

    private LatencyTracker mLatencyTracker;
    private Sensor mDebugSensor;
    private Sensor mPreindicationSensor;
    private boolean mRawSensorLoggingEnabled;
    private boolean mRotationPreindicationEnabled;
    private boolean mServiceRunning = false;
    private int mLastPreIndication = -1;
    private SensorData[] mSensorData = new SensorData[SENSOR_DATA_SIZE];
    private int mSensorDataIndex = 0;

    private final BroadcastReceiver mScreenEventBroadcastReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent.getAction().equals(Intent.ACTION_SCREEN_ON)) {
                        registerRequiredSensors();
                    } else if (intent.getAction().equals(Intent.ACTION_SCREEN_OFF)) {
                        unregisterSensors();
                        mLastPreIndication = -1;
                    }
                }
            };

    @Inject
    public AutorotateDataService(
            Context context,
            SensorManager sensorManager,
            DataLogger dataLogger,
            BroadcastDispatcher broadcastDispatcher,
            DeviceConfigProxy deviceConfig,
            @Main DelayableExecutor mainExecutor) {
        mContext = context;
        mSensorManager = sensorManager;
        mSensorDataLogger = dataLogger;
        mBroadcastDispatcher = broadcastDispatcher;
        mDeviceConfig = deviceConfig;
        mMainExecutor = mainExecutor;
    }

    /** Starts listening to the logging flags. */
    public void init() {
        mLatencyTracker = LatencyTracker.getInstance(mContext);
        readFlagsToControlSensorLogging();
        mDeviceConfig.addOnPropertiesChangedListener(
                DeviceConfig.NAMESPACE_WINDOW_MANAGER,
                mMainExecutor,
                properties -> {
                    if (properties.getKeyset().contains(KEY_LOG_RAW_SENSOR_DATA)
                            || properties.getKeyset().contains(KEY_LOG_ROTATION_PREINDICATION)) {
                        readFlagsToControlSensorLogging();
                    }
                });
    }

    private void readFlagsToControlSensorLogging() {
        mRawSensorLoggingEnabled =
                mDeviceConfig.getBoolean(
                        DeviceConfig.NAMESPACE_WINDOW_MANAGER, KEY_LOG_RAW_SENSOR_DATA, false);
        mRotationPreindicationEnabled =
                mDeviceConfig.getBoolean(
                        DeviceConfig.NAMESPACE_WINDOW_MANAGER,
                        KEY_LOG_ROTATION_PREINDICATION,
                        false);
        if (!mRawSensorLoggingEnabled && !mRotationPreindicationEnabled) {
            if (mServiceRunning) {
                mSensorDataLogger.unregisterPullAtomCallback();
                mBroadcastDispatcher.unregisterReceiver(mScreenEventBroadcastReceiver);
                unregisterSensors();
                mServiceRunning = false;
            }
            unregisterSensors();
            return;
        }
        if (!mServiceRunning) {
            mSensorDataLogger.setStatsPullAtomCallback();
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            mBroadcastDispatcher.registerReceiver(mScreenEventBroadcastReceiver, filter);
            mServiceRunning = true;
        }
        registerRequiredSensors();
        if (!mRawSensorLoggingEnabled && mDebugSensor != null) {
            mSensorManager.unregisterListener(mSensorListener, mDebugSensor);
        }
        if (!mRotationPreindicationEnabled && mPreindicationSensor != null) {
            mSensorManager.unregisterListener(mSensorListener, mPreindicationSensor);
        }
    }

    private void registerRequiredSensors() {
        mSensorManager.registerListener(
                mSensorListener,
                mSensorManager.getDefaultSensor(Sensor.TYPE_DEVICE_ORIENTATION),
                SensorManager.SENSOR_DELAY_GAME);
        if (mRawSensorLoggingEnabled) {
            mDebugSensor = mSensorManager.getDefaultSensor(TYPE_DEVICE_ORIENTATION_DEBUG);
            mSensorManager.registerListener(
                    mSensorListener, mDebugSensor, SensorManager.SENSOR_DELAY_GAME);
        }
        if (mRotationPreindicationEnabled) {
            mPreindicationSensor =
                    mSensorManager.getDefaultSensor(TYPE_DEVICE_ORIENTATION_PREINDICATION);
            mSensorManager.registerListener(
                    mSensorListener, mPreindicationSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    private void unregisterSensors() {
        mSensorManager.unregisterListener(mSensorListener);
        mSensorDataLogger.clearDataQueue();
    }

    private class SensorListener implements SensorEventListener {
        @Override
        public void onSensorChanged(SensorEvent event) {
            int type = event.sensor.getType();
            if (type == Sensor.TYPE_DEVICE_ORIENTATION) {
                int rotation = (int) event.values[0];
                if (rotation < Surface.ROTATION_0 || rotation > Surface.ROTATION_270) {
                    return;
                }
                mSensorData = new SensorData[SENSOR_DATA_SIZE];
                mSensorDataIndex = 0;
                mMainExecutor.executeDelayed(
                        new SensorDataReadyRunnable(
                                rotation, TimeUnit.NANOSECONDS.toMillis(event.timestamp)),
                        DATA_READY_DELAY_MS,
                        TimeUnit.MILLISECONDS);
                if (mPreindicationSensor != null && rotation == mLastPreIndication) {
                    mLatencyTracker.onActionEnd(LatencyTracker.ACTION_ROTATE_SCREEN_SENSOR);
                }
            } else if (type == TYPE_DEVICE_ORIENTATION_DEBUG) {
                if (mSensorDataIndex >= SENSOR_DATA_SIZE) {
                    mSensorDataIndex = 0;
                    return;
                }
                mSensorData[mSensorDataIndex++] =
                        new SensorData(
                                event.values[0],
                                event.values[1],
                                event.values[2],
                                (int) event.values[3],
                                TimeUnit.NANOSECONDS.toMillis(event.timestamp));
            } else if (type == TYPE_DEVICE_ORIENTATION_PREINDICATION) {
                if (mPreindicationSensor == null) {
                    return;
                }
                int rotation = (int) event.values[0];
                mLatencyTracker.onActionStart(LatencyTracker.ACTION_ROTATE_SCREEN_SENSOR);
                mLastPreIndication = rotation;
                mSensorDataLogger.logRotationPreindication(
                        TimeUnit.NANOSECONDS.toMillis(event.timestamp), rotation);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    }

    private class SensorDataReadyRunnable implements Runnable {
        private final int mRotation;
        private final long mRotationTimestampMillis;

        SensorDataReadyRunnable(int rotation, long rotationTimestampMillis) {
            mRotation = rotation;
            mRotationTimestampMillis = rotationTimestampMillis;
        }

        @Override
        public void run() {
            mSensorDataLogger.queueDataIfNeeded(mSensorData, mRotation);
            mSensorDataLogger.logRotationDataReady(mRotationTimestampMillis, mRotation);
        }
    }
}
