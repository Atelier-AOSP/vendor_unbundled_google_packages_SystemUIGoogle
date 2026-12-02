/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.input;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.DisplayManagerGlobal;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.IServiceCallback;
import android.os.Looper;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.Trace;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.DisplayInfo;

import com.android.internal.os.BackgroundThread;
import com.android.wm.shell.sysui.DisplayImeChangeListener;
import com.android.wm.shell.sysui.ShellInterface;

import com.google.android.systemui.res.R;
import com.google.input.ContextPacket;
import com.google.input.ITouchContextService;
import com.google.input.ImeState;

/**
 * Sends the touch HAL the context it tunes touch for: display rotation, audio mode and
 * communication device, IME bounds, and the touch sensitivity settings.
 */
public class TouchContextService {
    private static final String TAG = "TouchContextService.java";
    private static final String INTERFACE_NAME = ITouchContextService.DESCRIPTOR + "/default";
    private static final String ADAPTIVE_TOUCH_SENSITIVITY_ENABLED =
            "adaptive_touch_sensitivity_enabled";
    private static final String TOUCH_SENSITIVITY_ENABLED = "touch_sensitivity_enabled";

    private final IServiceCallback mServiceCallback =
            new IServiceCallback.Stub() {
                @Override
                public void onRegistration(String name, IBinder binder) {
                    if (binder == null) {
                        Log.e(TAG, "ServiceCallback.onRegistration: binder is `null`.");
                        return;
                    }
                    if (!INTERFACE_NAME.equals(name)) {
                        Log.e(
                                TAG,
                                "onServiceRegistration name mismatch – received name: \""
                                        + name
                                        + "\", expected name: \""
                                        + INTERFACE_NAME
                                        + "\"");
                        return;
                    }
                    onServiceRegistered(binder);
                }
            };

    private final DisplayManager.DisplayListener mDisplayListener =
            new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int displayId) {}

                @Override
                public void onDisplayRemoved(int displayId) {}

                @Override
                public void onDisplayChanged(int displayId) {
                    Trace.beginSection("TouchContextService.mDisplayListener#onDisplayChanged");
                    try {
                        if (displayId != Display.DEFAULT_DISPLAY) {
                            return;
                        }
                        DisplayInfo displayInfo =
                                DisplayManagerGlobal.getInstance().getDisplayInfo(displayId);
                        if (displayInfo == null) {
                            Log.e(TAG, "could not get DisplayInfo for display " + displayId + ".");
                            return;
                        }
                        byte orientation = (byte) displayInfo.rotation;
                        synchronized (mContextPacket) {
                            if (mContextPacket.orientation == orientation) {
                                return;
                            }
                            mContextPacket.orientation = orientation;
                        }
                        updateTouchContext();
                    } finally {
                        Trace.endSection();
                    }
                }
            };

    private final AudioManager.OnModeChangedListener mAudioModeListener =
            new AudioManager.OnModeChangedListener() {
                @Override
                public void onModeChanged(int mode) {
                    byte audioMode = (byte) mode;
                    synchronized (mContextPacket) {
                        if (mContextPacket.audioMode == audioMode) {
                            return;
                        }
                        mContextPacket.audioMode = audioMode;
                    }
                    updateTouchContext();
                }
            };

    private final AudioManager.OnCommunicationDeviceChangedListener mCommDeviceListener =
            new AudioManager.OnCommunicationDeviceChangedListener() {
                @Override
                public void onCommunicationDeviceChanged(AudioDeviceInfo device) {
                    synchronized (mContextPacket) {
                        byte audioDeviceInfo =
                                device != null
                                        ? (byte) device.getType()
                                        : AudioDeviceInfo.TYPE_UNKNOWN;
                        if (mContextPacket.audioDeviceInfo == audioDeviceInfo) {
                            return;
                        }
                        mContextPacket.audioDeviceInfo = audioDeviceInfo;
                    }
                    updateTouchContext();
                }
            };

    private final DisplayImeChangeListener mDisplayImeChangeListener =
            new DisplayImeChangeListener() {
                @Override
                public void onImeBoundsChanged(int displayId, Rect bounds) {
                    if (bounds == null) {
                        return;
                    }
                    synchronized (mContextPacket) {
                        ImeState imeState = mContextPacket.imeState;
                        imeState.displayId = displayId;
                        imeState.top = bounds.top;
                        imeState.left = bounds.left;
                        imeState.bottom = bounds.bottom;
                        imeState.right = bounds.right;
                    }
                    updateTouchContext();
                }

                @Override
                public void onImeVisibilityChanged(int displayId, boolean isShowing) {
                    synchronized (mContextPacket) {
                        ImeState imeState = mContextPacket.imeState;
                        imeState.displayId = displayId;
                        imeState.visible = isShowing;
                        if (!isShowing) {
                            imeState.top = 0;
                            imeState.left = 0;
                            imeState.bottom = 0;
                            imeState.right = 0;
                        }
                    }
                    updateTouchContext();
                }
            };

    private final ContentObserver mAdaptiveTouchSensitivityObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    super.onChange(selfChange);
                    updateAdaptiveTouchSensitivity();
                    updateTouchContext();
                }
            };

    private final ContentObserver mScreenProtectorModeObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    super.onChange(selfChange);
                    updateScreenProtectorMode();
                    updateTouchContext();
                }
            };

    private final Object mServiceLock = new Object();
    private final ContextPacket mContextPacket = new ContextPacket();
    private final DisplayManager mDisplayManager;
    private final AudioManager mAudioManager;
    private final Context mContext;
    private final ContentResolver mContentResolver;
    private final ShellInterface mShellInterface;

    private ITouchContextService mTouchContextService;

    public TouchContextService(Context context, ShellInterface shellInterface) {
        mDisplayManager = context.getSystemService(DisplayManager.class);
        mAudioManager = context.getSystemService(AudioManager.class);
        mContext = context;
        mContentResolver = context.getContentResolver();
        mShellInterface = shellInterface;

        // -1 marks a value the HAL has not been told yet.
        mContextPacket.orientation = -1;
        mContextPacket.audioMode = AudioManager.MODE_NORMAL;
        mContextPacket.adaptiveTouchSensitivity = -1;
        mContextPacket.screenProtectorMode = -1;
        mContextPacket.imeState = new ImeState();

        try {
            if (!ServiceManager.isDeclared(INTERFACE_NAME)) {
                Log.d(
                        TAG,
                        "No ITouchContextService declared in manifest, not sending input context.");
                return;
            }
        } catch (SecurityException e) {
            Log.e(TAG, "Unable to check if AIDL service is declared. " + e);
            return;
        }
        try {
            ServiceManager.registerForNotifications(INTERFACE_NAME, mServiceCallback);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to register for notifications.", e);
        }
    }

    private void onServiceRegistered(IBinder binder) {
        try {
            binder.linkToDeath(() -> onServiceDied(binder), 0);
        } catch (RemoteException e) {
            Log.e(
                    TAG,
                    "Failed to link to death on ITouchContextService. Binder is probably dead.",
                    e);
            return;
        }
        synchronized (mServiceLock) {
            mTouchContextService = ITouchContextService.Stub.asInterface(binder);
        }
        mAudioManager.addOnModeChangedListener(BackgroundThread.getExecutor(), mAudioModeListener);
        mAudioManager.addOnCommunicationDeviceChangedListener(
                BackgroundThread.getExecutor(), mCommDeviceListener);
        mDisplayManager.registerDisplayListener(mDisplayListener, BackgroundThread.getHandler());
        BackgroundThread.getHandler()
                .post(() -> mDisplayListener.onDisplayChanged(Display.DEFAULT_DISPLAY));
        mShellInterface.addDisplayImeChangeListener(
                mDisplayImeChangeListener, BackgroundThread.getExecutor());
        mContentResolver.registerContentObserver(
                Settings.Secure.getUriFor(ADAPTIVE_TOUCH_SENSITIVITY_ENABLED),
                false,
                mAdaptiveTouchSensitivityObserver);
        mContentResolver.registerContentObserver(
                Settings.Secure.getUriFor(TOUCH_SENSITIVITY_ENABLED),
                false,
                mScreenProtectorModeObserver);
        updateAdaptiveTouchSensitivity();
        updateScreenProtectorMode();
        updateTouchContext();
    }

    private void onServiceDied(IBinder binder) {
        synchronized (mServiceLock) {
            if (mTouchContextService.asBinder() == binder) {
                mTouchContextService = null;
            }
        }
        mDisplayManager.unregisterDisplayListener(mDisplayListener);
        mAudioManager.removeOnModeChangedListener(mAudioModeListener);
        mAudioManager.removeOnCommunicationDeviceChangedListener(mCommDeviceListener);
        mShellInterface.removeDisplayImeChangeListener(mDisplayImeChangeListener);
        mContentResolver.unregisterContentObserver(mAdaptiveTouchSensitivityObserver);
        mContentResolver.unregisterContentObserver(mScreenProtectorModeObserver);
    }

    private void updateAdaptiveTouchSensitivity() {
        synchronized (mContextPacket) {
            if (mContext.getResources()
                    .getBoolean(R.bool.config_adaptive_touch_sensitivity_enabled)) {
                mContextPacket.adaptiveTouchSensitivity =
                        (byte)
                                Settings.Secure.getInt(
                                        mContentResolver, ADAPTIVE_TOUCH_SENSITIVITY_ENABLED, 1);
            } else {
                mContextPacket.adaptiveTouchSensitivity = 0;
            }
        }
    }

    private void updateScreenProtectorMode() {
        synchronized (mContextPacket) {
            mContextPacket.screenProtectorMode =
                    (byte) Settings.Secure.getInt(mContentResolver, TOUCH_SENSITIVITY_ENABLED, 0);
        }
    }

    private void updateTouchContext() {
        synchronized (mServiceLock) {
            if (mTouchContextService == null) {
                Log.e(TAG, "mTouchContextService is null.");
                Log.e(TAG, "Failed to get touch context service, dropping context packet.");
                return;
            }
            try {
                synchronized (mContextPacket) {
                    mTouchContextService.updateContext(mContextPacket);
                }
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to send input context packet.", e);
            }
        }
    }
}
