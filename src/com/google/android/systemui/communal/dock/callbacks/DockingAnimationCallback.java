/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.callbacks;

import android.content.Context;
import android.content.res.Resources;
import android.util.Log;
import android.view.WindowManager;

import androidx.annotation.NonNull;

import com.android.internal.logging.UiEventLogger;
import com.android.internal.logging.UiEventLoggerImpl;
import com.android.systemui.charging.WirelessChargingAnimation;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.shared.condition.Monitor;
import com.android.systemui.shared.recents.utilities.Utilities;
import com.android.systemui.statusbar.commandline.Command;
import com.android.systemui.statusbar.commandline.CommandRegistry;
import com.android.systemui.surfaceeffects.core.ripple.RippleShader.RippleShape;
import com.android.systemui.utils.windowmanager.WindowManagerProvider;

import com.google.android.systemui.res.R;

import java.io.PrintWriter;
import java.util.List;

import javax.inject.Inject;

/** Plays the charging ripple when the device is docked. */
public class DockingAnimationCallback implements Monitor.Callback {
    private static final String TAG = "DockingAnimation";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final UiEventLogger mUiEventLogger = new UiEventLoggerImpl();
    private final Context mContext;
    private final int mAnimationTransitionDelayMs;
    private final WindowManager mWindowManager;
    private final WindowManagerProvider mWindowManagerProvider;

    @Inject
    public DockingAnimationCallback(
            Context context,
            @Main Resources resources,
            CommandRegistry commandRegistry,
            WindowManager windowManager,
            WindowManagerProvider windowManagerProvider) {
        mContext = context;
        mAnimationTransitionDelayMs =
                resources.getInteger(R.integer.config_dock_animation_delay_ms);
        commandRegistry.registerCommand("docking-ripple", () -> new DockingRippleCommand());
        mWindowManager = windowManager;
        mWindowManagerProvider = windowManagerProvider;
    }

    @Override
    public void onConditionsChanged(boolean allConditionsMet) {
        if (DEBUG) {
            Log.d(TAG, "onConditionsChanged:" + allConditionsMet);
        }
        if (allConditionsMet) {
            showChargingAnimation();
        }
    }

    void showChargingAnimation() {
        createChargingAnimation().show(mAnimationTransitionDelayMs);
    }

    WirelessChargingAnimation createChargingAnimation() {
        return WirelessChargingAnimation.makeChargingAnimationWithNoBatteryLevel(
                mContext, getRippleShape(), mUiEventLogger, mWindowManager, mWindowManagerProvider);
    }

    RippleShape getRippleShape() {
        return Utilities.isLargeScreen(mContext) ? RippleShape.ROUNDED_BOX : RippleShape.CIRCLE;
    }

    private class DockingRippleCommand implements Command {
        @Override
        public void execute(@NonNull PrintWriter pw, @NonNull List<String> args) {
            showChargingAnimation();
        }

        @Override
        public void help(@NonNull PrintWriter pw) {
            // ??? R8 removed the stock help text.
            pw.println("Usage: adb shell cmd statusbar docking-ripple");
        }
    }
}
