/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.DeadObjectException;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import com.google.android.systemui.elmyra.ElmyraServiceProxy;
import com.google.android.systemui.elmyra.IElmyraService;
import com.google.android.systemui.elmyra.IElmyraServiceGestureListener;
import com.google.android.systemui.elmyra.IElmyraServiceListener;
import com.google.android.systemui.elmyra.feedback.FeedbackEffect;
import com.google.android.systemui.elmyra.sensors.GestureSensor;

import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.Executor;

/** Action that forwards the gesture to an app registered with {@link ElmyraServiceProxy}. */
public abstract class ServiceAction extends Action implements IBinder.DeathRecipient {
    private static final String TAG = "Elmyra/ServiceAction";

    protected final Context mContext;
    private final IBinder mToken = new Binder();
    private final ElmyraServiceListener mElmyraServiceListener = new ElmyraServiceListener();
    private IElmyraService mElmyraService;
    private IElmyraServiceGestureListener mElmyraServiceGestureListener;

    private final ServiceConnection mElmyraServiceConnection =
            new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    mElmyraService = IElmyraService.Stub.asInterface(service);
                    try {
                        mElmyraService.registerServiceListener(mToken, mElmyraServiceListener);
                    } catch (RemoteException e) {
                        Log.e(TAG, "Error registering listener", e);
                    }
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    mElmyraService = null;
                }
            };

    private class ElmyraServiceListener extends IElmyraServiceListener.Stub {
        @Override
        public void setListener(IBinder token, IBinder listener) {
            if (!checkSupportedCaller()) {
                return;
            }
            if (listener == null && mElmyraServiceGestureListener == null) {
                return;
            }
            IElmyraServiceGestureListener gestureListener =
                    IElmyraServiceGestureListener.Stub.asInterface(listener);
            if (gestureListener != mElmyraServiceGestureListener) {
                mElmyraServiceGestureListener = gestureListener;
                notifyListener();
            }
            if (token != null) {
                try {
                    if (listener != null) {
                        token.linkToDeath(ServiceAction.this, 0);
                    } else {
                        token.unlinkToDeath(ServiceAction.this, 0);
                    }
                } catch (RemoteException e) {
                    Log.e(TAG, "RemoteException during linkToDeath", e);
                } catch (NoSuchElementException e) {
                    // The token was not linked.
                }
            }
        }

        @Override
        public void triggerAction() {
            if (checkSupportedCaller()) {
                ServiceAction.this.triggerAction();
            }
        }
    }

    public ServiceAction(Context context, Executor executor, List<FeedbackEffect> feedbackEffects) {
        super(executor, feedbackEffects);
        mContext = context;
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(context, ElmyraServiceProxy.class));
            context.bindService(intent, mElmyraServiceConnection, Context.BIND_AUTO_CREATE);
        } catch (SecurityException e) {
            Log.e(TAG, "Unable to bind to ElmyraServiceProxy", e);
        }
    }

    /** Returns whether the binder caller may control this action. */
    protected abstract boolean checkSupportedCaller();

    protected void triggerAction() {}

    @Override
    public void binderDied() {
        Log.w(TAG, "Binder died");
        mElmyraServiceGestureListener = null;
        notifyListener();
    }

    @Override
    public boolean isAvailable() {
        return mElmyraServiceGestureListener != null;
    }

    @Override
    public void onProgress(float progress, int stage) {
        if (mElmyraServiceGestureListener == null) {
            return;
        }
        updateFeedbackEffects(progress, stage);
        try {
            mElmyraServiceGestureListener.onGestureProgress(progress, stage);
        } catch (DeadObjectException e) {
            Log.e(TAG, "Listener crashed or closed without unregistering", e);
            mElmyraServiceGestureListener = null;
            notifyListener();
        } catch (RemoteException e) {
            Log.e(TAG, "Unable to send progress, setting listener to null", e);
            mElmyraServiceGestureListener = null;
            notifyListener();
        }
    }

    @Override
    public void onTrigger(GestureSensor.DetectionProperties detectionProperties) {
        if (mElmyraServiceGestureListener == null) {
            return;
        }
        triggerFeedbackEffects(detectionProperties);
        try {
            mElmyraServiceGestureListener.onGestureDetected();
        } catch (DeadObjectException e) {
            Log.e(TAG, "Listener crashed or closed without unregistering", e);
            mElmyraServiceGestureListener = null;
            notifyListener();
        } catch (RemoteException e) {
            Log.e(TAG, "Unable to send onGestureDetected; removing listener", e);
            mElmyraServiceGestureListener = null;
            notifyListener();
        }
    }

    /** Returns whether {@code packageName} owns the calling binder uid. */
    protected final boolean isCallingPackage(String packageName) {
        String[] packages = mContext.getPackageManager().getPackagesForUid(Binder.getCallingUid());
        return packages != null && Arrays.asList(packages).contains(packageName);
    }
}
