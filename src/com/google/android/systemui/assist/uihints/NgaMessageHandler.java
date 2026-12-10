/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.app.PendingIntent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;

import com.android.systemui.assist.AssistManager;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.shared.system.QuickStepContract;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/** Dispatches the UI hints the assistant sends through {@code onSetUiHints}. */
@SysUISingleton
public class NgaMessageHandler {
    private static final String TAG = "NgaMessageHandler";

    public static final boolean VERBOSE =
            Build.TYPE.toLowerCase(Locale.ROOT).contains("debug")
                    || Build.TYPE.toLowerCase(Locale.ROOT).equals("eng");

    static final String ACTION_CONFIG = "config";
    static final String ACTION_GESTURE_NAV_BAR_VISIBLE = "gesture_nav_bar_visible";
    static final String ACTION_SWIPE = "swipe";
    static final String ACTION_GO_BACK = "go_back";

    static final String KEY_NGA_IS_ASSISTANT = "nga_is_assistant";
    static final String KEY_CAPABILITIES_CALLBACK = "capabilities_callback";
    static final String KEY_VISIBLE = "visible";
    static final String KEY_SWIPE_ACTION = "swipe_action";

    /** Configuration the assistant sends with {@code config}. */
    public static class ConfigInfo {
        public final boolean ngaIsAssistant;
        @Nullable public final PendingIntent capabilitiesCallback;

        ConfigInfo(Bundle bundle) {
            ngaIsAssistant = bundle.getBoolean(KEY_NGA_IS_ASSISTANT);
            capabilitiesCallback = bundle.getParcelable(KEY_CAPABILITIES_CALLBACK);
        }
    }

    /** Receives {@code config}. */
    public interface ConfigInfoListener {
        void onConfigInfo(ConfigInfo configInfo);
    }

    /** Receives {@code go_back}. */
    public interface GoBackListener {
        void onGoBack();
    }

    /** Receives {@code swipe}. */
    public interface SwipeListener {
        void onSwipe(Bundle args);
    }

    /** Receives {@code gesture_nav_bar_visible}. */
    public interface NavBarVisibilityListener {
        void onVisibleRequest(boolean visible);
    }

    private final NgaUiController mNgaUiController;
    private final AssistantPresenceHandler mAssistantPresenceHandler;
    private final Set<ConfigInfoListener> mConfigInfoListeners;
    private final Set<GoBackListener> mGoBackListeners;
    private final Set<SwipeListener> mSwipeListeners;
    private final Set<NavBarVisibilityListener> mNavBarVisibilityListeners;
    private final Handler mHandler;

    private boolean mIsGestureNav;

    @Inject
    NgaMessageHandler(
            NgaUiController ngaUiController,
            AssistantPresenceHandler assistantPresenceHandler,
            NavigationModeController navigationModeController,
            Set<ConfigInfoListener> configInfoListeners,
            Set<GoBackListener> goBackListeners,
            Set<SwipeListener> swipeListeners,
            Set<NavBarVisibilityListener> navBarVisibilityListeners,
            @Main Handler handler) {
        mNgaUiController = ngaUiController;
        mAssistantPresenceHandler = assistantPresenceHandler;
        mConfigInfoListeners = configInfoListeners;
        mGoBackListeners = goBackListeners;
        mSwipeListeners = swipeListeners;
        mNavBarVisibilityListeners = navBarVisibilityListeners;
        mHandler = handler;
        mIsGestureNav =
                QuickStepContract.isGesturalMode(
                        navigationModeController.addListener(
                                mode -> mIsGestureNav = QuickStepContract.isGesturalMode(mode)));
    }

    /** Handles {@code bundle} on the main thread, then runs {@code callback}. */
    public void processBundle(Bundle bundle, Runnable callback) {
        if (Looper.myLooper() != mHandler.getLooper()) {
            mHandler.post(() -> processBundle(bundle, callback));
            return;
        }

        if (VERBOSE) {
            for (String key : bundle.keySet()) {
                // ??? R8 strips Log.v, so only the value lookup survives; the message format is
                // not recoverable.
                Log.v(TAG, key + "=" + Objects.toString(bundle.get(key)));
            }
        }

        String action = bundle.getString(AssistManager.ACTION_KEY, "");
        if (action.isEmpty()) {
            Log.w(TAG, "No action specified, ignoring");
            return;
        }

        boolean isNgaAssistant = mAssistantPresenceHandler.isNgaAssistant();
        boolean handled = handleAnyAssistantMessage(action, bundle);
        if (!handled && isNgaAssistant) {
            handled = handleNgaMessage(action, bundle);
        }
        if (!handled) {
            Log.w(
                    TAG,
                    "Invalid action \""
                            + action
                            + "\" for state:\n  NGA is Assistant = "
                            + isNgaAssistant);
        }
        callback.run();
    }

    private boolean handleAnyAssistantMessage(String action, Bundle bundle) {
        switch (action) {
            case ACTION_CONFIG:
                ConfigInfo configInfo = new ConfigInfo(bundle);
                for (ConfigInfoListener listener : mConfigInfoListeners) {
                    listener.onConfigInfo(configInfo);
                }
                mNgaUiController.refresh();
                return true;
            case ACTION_GESTURE_NAV_BAR_VISIBLE:
                if (mIsGestureNav) {
                    boolean visible = bundle.getBoolean(KEY_VISIBLE, true);
                    for (NavBarVisibilityListener listener : mNavBarVisibilityListeners) {
                        listener.onVisibleRequest(visible);
                    }
                }
                return true;
            default:
                return false;
        }
    }

    private boolean handleNgaMessage(String action, Bundle bundle) {
        switch (action) {
            case ACTION_SWIPE:
                Bundle swipeAction = bundle.getParcelable(KEY_SWIPE_ACTION, Bundle.class);
                if (swipeAction == null) {
                    Log.e(TAG, "Missing swipe action argument, ignoring request");
                } else {
                    for (SwipeListener listener : mSwipeListeners) {
                        listener.onSwipe(swipeAction);
                    }
                }
                return true;
            case ACTION_GO_BACK:
                for (GoBackListener listener : mGoBackListeners) {
                    listener.onGoBack();
                }
                return true;
            default:
                return false;
        }
    }
}
