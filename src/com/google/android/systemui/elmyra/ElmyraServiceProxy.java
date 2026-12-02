/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets privileged apps (Settings, the camera) take over the gesture: they register a gesture
 * listener here, and the matching {@link com.google.android.systemui.elmyra.actions.ServiceAction}
 * forwards the gesture to it.
 */
public class ElmyraServiceProxy extends Service {
    private static final String TAG = "Elmyra/ElmyraServiceProxy";
    private static final String CONFIGURE_ASSIST_GESTURE =
            "com.google.android.elmyra.permission.CONFIGURE_ASSIST_GESTURE";

    private final List<ElmyraServiceListener> mElmyraServiceListeners = new ArrayList<>();

    private final IElmyraService.Stub mBinder =
            new IElmyraService.Stub() {
                @Override
                public void registerGestureListener(IBinder token, IBinder listener) {
                    checkPermission();
                    try {
                        for (int i = mElmyraServiceListeners.size() - 1; i >= 0; i--) {
                            IElmyraServiceListener serviceListener =
                                    mElmyraServiceListeners.get(i).getListener();
                            if (serviceListener == null) {
                                mElmyraServiceListeners.remove(i);
                            } else {
                                serviceListener.setListener(token, listener);
                            }
                        }
                    } catch (RemoteException e) {
                        Log.e(TAG, "Action isn't connected", e);
                    }
                }

                @Override
                public void triggerAction() {
                    checkPermission();
                    try {
                        for (int i = mElmyraServiceListeners.size() - 1; i >= 0; i--) {
                            IElmyraServiceListener serviceListener =
                                    mElmyraServiceListeners.get(i).getListener();
                            if (serviceListener == null) {
                                mElmyraServiceListeners.remove(i);
                            } else {
                                serviceListener.triggerAction();
                            }
                        }
                    } catch (RemoteException e) {
                        Log.e(TAG, "Error launching assistant", e);
                    }
                }

                @Override
                public void registerServiceListener(IBinder token, IBinder listener) {
                    checkPermission();
                    if (token == null) {
                        Log.e(TAG, "Binder token must not be null");
                        return;
                    }
                    if (listener == null) {
                        for (int i = 0; i < mElmyraServiceListeners.size(); i++) {
                            if (token.equals(mElmyraServiceListeners.get(i).getToken())) {
                                mElmyraServiceListeners.get(i).unlinkToDeath();
                                mElmyraServiceListeners.remove(i);
                                return;
                            }
                        }
                        return;
                    }
                    mElmyraServiceListeners.add(
                            new ElmyraServiceListener(
                                    token, IElmyraServiceListener.Stub.asInterface(listener)));
                }
            };

    private static final class ElmyraServiceListener implements IBinder.DeathRecipient {
        private IBinder mToken;
        private IElmyraServiceListener mListener;

        ElmyraServiceListener(IBinder token, IElmyraServiceListener listener) {
            mToken = token;
            mListener = listener;
            linkToDeath();
        }

        private void linkToDeath() {
            if (mToken != null) {
                try {
                    mToken.linkToDeath(this, 0);
                } catch (RemoteException e) {
                    Log.e(TAG, "Unable to linkToDeath", e);
                }
            }
        }

        void unlinkToDeath() {
            if (mToken != null) {
                mToken.unlinkToDeath(this, 0);
            }
        }

        IElmyraServiceListener getListener() {
            return mListener;
        }

        IBinder getToken() {
            return mToken;
        }

        @Override
        public void binderDied() {
            Log.w(TAG, "ElmyraServiceListener binder died");
            mToken = null;
            mListener = null;
        }
    }

    private void checkPermission() {
        enforceCallingOrSelfPermission(
                CONFIGURE_ASSIST_GESTURE, "Must have " + CONFIGURE_ASSIST_GESTURE + " permission");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY_COMPATIBILITY;
    }
}
