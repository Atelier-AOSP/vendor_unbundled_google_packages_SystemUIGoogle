/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.metrics.LogMaker;
import android.view.MotionEvent;
import android.view.View;

import com.android.internal.logging.MetricsLogger;
import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.systemui.assist.AssistLogger;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.assist.AssistantSessionEvent;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.shared.system.QuickStepContract;

import dagger.Lazy;

import javax.inject.Inject;

/** Dismisses the assistant when the user touches the scrim. */
@SysUISingleton
public class TouchInsideHandler implements View.OnClickListener, View.OnTouchListener {
    private final AssistLogger mAssistLogger;

    private Runnable mFallback;
    private boolean mInGesturalMode;

    @Inject
    TouchInsideHandler(
            Lazy<AssistManager> assistManager,
            NavigationModeController navigationModeController,
            AssistLogger assistLogger) {
        mAssistLogger = assistLogger;
        mFallback = () -> assistManager.get().hideAssist();
        mInGesturalMode =
                QuickStepContract.isGesturalMode(
                        navigationModeController.addListener(
                                mode -> mInGesturalMode = QuickStepContract.isGesturalMode(mode)));
    }

    void setFallback(Runnable fallback) {
        mFallback = fallback;
    }

    @Override
    public void onClick(View v) {
        onTouchInside();
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        if (mInGesturalMode) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                onTouchInside();
            }
        } else if (event.getAction() == MotionEvent.ACTION_UP) {
            onTouchInside();
        }
        return true;
    }

    private void onTouchInside() {
        mFallback.run();
        mAssistLogger.reportAssistantSessionEvent(
                AssistantSessionEvent.ASSISTANT_SESSION_USER_DISMISS);
        MetricsLogger.action(
                new LogMaker(MetricsEvent.ASSISTANT)
                        .setType(MetricsEvent.TYPE_DISMISS)
                        .setSubtype(AssistManager.DISMISS_REASON_TAP));
    }
}
