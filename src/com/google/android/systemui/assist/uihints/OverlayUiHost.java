/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.view.WindowManager;

import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.res.R;

import javax.inject.Inject;

/** Hosts the assistant UI in its own window above the navigation bar. */
@SysUISingleton
public class OverlayUiHost {
    private final AssistUIView mRoot;
    private final WindowManager mWindowManager;

    private boolean mAttached = false;
    private WindowManager.LayoutParams mLayoutParams;

    @Inject
    OverlayUiHost(Context context, WindowManager windowManager) {
        mRoot =
                (AssistUIView)
                        LayoutInflater.from(context).inflate(R.layout.assist_ui, null, false);
        mWindowManager = windowManager;
    }

    ViewGroup getParent() {
        return mRoot;
    }

    void setAssistState(boolean show) {
        if (show && !mAttached) {
            mLayoutParams =
                    new WindowManager.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            0,
                            0,
                            WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                            PixelFormat.TRANSLUCENT);
            mLayoutParams.gravity = Gravity.BOTTOM;
            mLayoutParams.privateFlags = WindowManager.LayoutParams.PRIVATE_FLAG_NO_MOVE_ANIMATION;
            mLayoutParams.setFitInsetsTypes(0 /* types */);
            mLayoutParams.setTitle("Assist");
            mWindowManager.addView(mRoot, mLayoutParams);
            mAttached = true;
        } else if (!show && mAttached) {
            mWindowManager.removeViewImmediate(mRoot);
            mAttached = false;
        }
    }
}
