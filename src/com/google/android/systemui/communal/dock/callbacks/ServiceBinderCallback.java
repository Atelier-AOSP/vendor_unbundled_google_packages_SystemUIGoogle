/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shared.condition.Monitor;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;

import java.util.concurrent.Executor;

/** Keeps a service bound while its conditions are met. */
public class ServiceBinderCallback implements Monitor.Callback {
    private static final String TAG = "ServiceBinderCallback";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final ServiceConnection mServiceConnection =
            new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    if (DEBUG) {
                        Log.d(TAG, "onServiceConnected:" + name);
                    }
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    if (DEBUG) {
                        Log.d(TAG, "onServiceDisconnected:" + name);
                    }
                }
            };

    private final Context mContext;
    private final Executor mExecutor;
    private final Intent mIntent;
    private boolean mBound;

    @AssistedInject
    public ServiceBinderCallback(
            Context context, @Main Executor executor, @Assisted Intent intent) {
        mContext = context;
        mExecutor = executor;
        mIntent = intent;
    }

    @Override
    public void onConditionsChanged(boolean allConditionsMet) {
        if (DEBUG) {
            Log.d(TAG, "onConditionsChanged:" + allConditionsMet);
        }
        if (mBound && !allConditionsMet) {
            if (DEBUG) {
                Log.d(TAG, "unbinding");
            }
            mContext.unbindService(mServiceConnection);
            mBound = false;
        } else if (!mBound && allConditionsMet) {
            if (DEBUG) {
                Log.d(TAG, "binding with intent:" + mIntent);
            }
            mContext.bindService(mIntent, Context.BIND_AUTO_CREATE, mExecutor, mServiceConnection);
            mBound = true;
        }
    }

    /** Creates a {@link ServiceBinderCallback} for one service intent. */
    @AssistedFactory
    public interface Factory {
        /** Creates a callback that binds {@code intent}. */
        ServiceBinderCallback create(Intent intent);
    }
}
