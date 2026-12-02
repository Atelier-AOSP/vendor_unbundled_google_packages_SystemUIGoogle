/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.app.ActivityManager;
import android.app.IActivityManager;
import android.app.TaskStackListener;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.UserInfo;
import android.os.RemoteException;
import android.util.Log;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;

import com.google.android.systemui.elmyra.ElmyraModule;
import com.google.android.systemui.elmyra.actions.Action;
import com.google.android.systemui.elmyra.actions.CameraAction;
import com.google.android.systemui.res.R;

import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import javax.inject.Inject;
import javax.inject.Named;

/** Blocks the gesture while the camera is in the foreground, unless the camera handles it. */
@SysUISingleton
public final class CameraVisibility extends Gate {
    private static final String TAG = "Elmyra/CameraVisibility";

    private final CameraAction mCameraAction;
    private final Set<Action> mExceptions;
    private final PackageManager mPackageManager;
    private final IActivityManager mActivityManager;
    private final KeyguardVisibility mKeyguardGate;
    private final PowerState mPowerState;
    private final String mCameraPackageName;
    private final Executor mUpdateExecutor;
    private boolean mCameraShowing;

    private final TaskStackListener mTaskStackListener =
            new TaskStackListener() {
                @Override
                public void onTaskStackChanged() {
                    mUpdateExecutor.execute(CameraVisibility.this::updateCameraIsShowing);
                }
            };

    private final Gate.Listener mGateListener =
            new Gate.Listener() {
                @Override
                public void onGateChanged(Gate gate) {
                    mUpdateExecutor.execute(CameraVisibility.this::updateCameraIsShowing);
                }
            };

    @Inject
    public CameraVisibility(
            Context context,
            @Main Executor executor,
            CameraAction cameraAction,
            PowerState powerState,
            PackageManager packageManager,
            KeyguardVisibility keyguardGate,
            @Named(ElmyraModule.FULL_SCREEN_ACTIONS) Set<Action> exceptions) {
        super(executor);
        mCameraAction = cameraAction;
        mExceptions = exceptions;
        mPackageManager = packageManager;
        mActivityManager = ActivityManager.getService();
        mKeyguardGate = keyguardGate;
        mPowerState = powerState;
        mKeyguardGate.setListener(mGateListener);
        mPowerState.setListener(mGateListener);
        mCameraPackageName =
                context.getResources().getString(R.string.google_camera_app_package_name);
        mUpdateExecutor = executor;
    }

    @Override
    protected boolean isBlocked() {
        for (Action action : mExceptions) {
            if (action.isAvailable()) {
                return false;
            }
        }
        return mCameraShowing && !mCameraAction.isAvailable();
    }

    @Override
    protected void onActivate() {
        mKeyguardGate.activate();
        mPowerState.activate();
        mCameraShowing = isCameraShowing();
        try {
            mActivityManager.registerTaskStackListener(mTaskStackListener);
        } catch (RemoteException e) {
            Log.e(TAG, "Could not register task stack listener", e);
        }
    }

    @Override
    protected void onDeactivate() {
        mKeyguardGate.deactivate();
        mPowerState.deactivate();
        try {
            mActivityManager.unregisterTaskStackListener(mTaskStackListener);
        } catch (RemoteException e) {
            Log.e(TAG, "Could not unregister task stack listener", e);
        }
    }

    private boolean isCameraShowing() {
        return isCameraTopActivity() && isCameraInForeground() && !mPowerState.isBlocking();
    }

    private boolean isCameraTopActivity() {
        try {
            List<ActivityManager.RunningTaskInfo> tasks = ActivityManager.getService().getTasks(1);
            if (tasks.isEmpty()) {
                return false;
            }
            return tasks.get(0).topActivity.getPackageName().equalsIgnoreCase(mCameraPackageName);
        } catch (RemoteException e) {
            Log.e(TAG, "unable to check task stack", e);
            return false;
        }
    }

    private boolean isCameraInForeground() {
        try {
            UserInfo currentUser = mActivityManager.getCurrentUser();
            int uid =
                    mPackageManager.getApplicationInfoAsUser(
                                    mCameraPackageName, 0, currentUser != null ? currentUser.id : 0)
                            .uid;
            List<ActivityManager.RunningAppProcessInfo> processes =
                    mActivityManager.getRunningAppProcesses();
            for (int i = 0; i < processes.size(); i++) {
                ActivityManager.RunningAppProcessInfo process = processes.get(i);
                if (process.uid == uid
                        && process.processName.equalsIgnoreCase(mCameraPackageName)) {
                    return process.importance
                            == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
                }
            }
        } catch (PackageManager.NameNotFoundException e) {
            // The camera isn't installed for this user.
        } catch (RemoteException e) {
            Log.e(TAG, "Could not check camera foreground status", e);
        }
        return false;
    }

    private void updateCameraIsShowing() {
        boolean cameraShowing = isCameraShowing();
        if (mCameraShowing != cameraShowing) {
            mCameraShowing = cameraShowing;
            notifyListener();
        }
    }
}
