/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.hardware.input.InputManager;
import android.hardware.input.InputManagerGlobal;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;

import com.android.systemui.dagger.SysUISingleton;

import javax.inject.Inject;

/** Injects a touchscreen swipe when the assistant asks for {@code swipe}. */
@SysUISingleton
public class SwipeHandler implements NgaMessageHandler.SwipeListener {
    private static final String TAG = "SwipeHandler";

    private static final String KEY_START_X = "start_x";
    private static final String KEY_START_Y = "start_y";
    private static final String KEY_END_X = "end_x";
    private static final String KEY_END_Y = "end_y";
    private static final String KEY_DURATION_MS = "duration_ms";
    private static final String KEY_NUM_MOTION_EVENTS = "num_motion_events";

    private static final int DEFAULT_DURATION_MS = 1000;
    private static final int DEFAULT_MOTION_EVENTS_PER_SECOND = 60;
    private static final int MAX_MOTION_EVENTS = 600;
    private static final int MAX_DURATION_MS = 10000;
    private static final int MILLIS_PER_SECOND = 1000;

    private static final int DEFAULT_DEVICE_ID = 0;
    private static final float DEFAULT_SIZE = 1.0f;
    private static final int DEFAULT_META_STATE = 0;
    private static final float DEFAULT_PRECISION_X = 1.0f;
    private static final float DEFAULT_PRECISION_Y = 1.0f;
    private static final int DEFAULT_EDGE_FLAGS = 0;

    private final Handler mUiHandler = new Handler(Looper.getMainLooper());

    @Inject
    SwipeHandler() {}

    @Override
    public void onSwipe(Bundle args) {
        float startX = args.getFloat(KEY_START_X, 0);
        float startY = args.getFloat(KEY_START_Y, 0);
        float endX = args.getFloat(KEY_END_X, 0);
        float endY = args.getFloat(KEY_END_Y, 0);
        int durationMs = args.getInt(KEY_DURATION_MS, DEFAULT_DURATION_MS);
        int numMotionEvents =
                args.getInt(
                        KEY_NUM_MOTION_EVENTS,
                        durationMs * DEFAULT_MOTION_EVENTS_PER_SECOND / MILLIS_PER_SECOND);
        if (numMotionEvents < 1 || numMotionEvents > MAX_MOTION_EVENTS) {
            Log.e(TAG, "Invalid number of motion events requested");
            return;
        }
        if (durationMs < 0 || durationMs > MAX_DURATION_MS) {
            Log.e(TAG, "Invalid swipe duration requested");
            return;
        }

        long startTimeMs = SystemClock.uptimeMillis();
        injectMotionEvent(MotionEvent.ACTION_DOWN, startTimeMs, startX, startY, 1.0f);
        long endTimeMs = startTimeMs + durationMs;
        int motionEventDeltaMs = durationMs / numMotionEvents;
        mUiHandler.postDelayed(
                new Runnable() {
                    @Override
                    public void run() {
                        long now = SystemClock.uptimeMillis();
                        if (now >= endTimeMs) {
                            injectMotionEvent(MotionEvent.ACTION_UP, now, endX, endY, 0.0f);
                            return;
                        }
                        float fraction = (float) (now - startTimeMs) / durationMs;
                        injectMotionEvent(
                                MotionEvent.ACTION_MOVE,
                                now,
                                lerp(startX, endX, fraction),
                                lerp(startY, endY, fraction),
                                1.0f);
                        mUiHandler.postDelayed(this, motionEventDeltaMs);
                    }
                },
                motionEventDeltaMs);
    }

    private static float lerp(float start, float end, float fraction) {
        return (end - start) * fraction + start;
    }

    private static void injectMotionEvent(int action, long when, float x, float y, float pressure) {
        MotionEvent event =
                MotionEvent.obtain(
                        when,
                        when,
                        action,
                        x,
                        y,
                        pressure,
                        DEFAULT_SIZE,
                        DEFAULT_META_STATE,
                        DEFAULT_PRECISION_X,
                        DEFAULT_PRECISION_Y,
                        getInputDeviceId(InputDevice.SOURCE_TOUCHSCREEN),
                        DEFAULT_EDGE_FLAGS);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        InputManagerGlobal.getInstance()
                .injectInputEvent(event, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
    }

    private static int getInputDeviceId(int inputSource) {
        for (int deviceId : InputDevice.getDeviceIds()) {
            if (InputDevice.getDevice(deviceId).supportsSource(inputSource)) {
                return deviceId;
            }
        }
        return DEFAULT_DEVICE_ID;
    }
}
