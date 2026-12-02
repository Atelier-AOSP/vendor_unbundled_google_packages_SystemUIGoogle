/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import static com.android.systemui.shared.system.QuickStepContract.SYSUI_STATE_ASSIST_GESTURE_CONSTRAINED;

import android.app.ActivityManager;
import android.content.Context;
import android.metrics.LogMaker;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.provider.Settings;
import android.util.Log;
import android.view.IWindowManager;
import android.view.WindowManager;

import com.android.internal.app.AssistUtils;
import com.android.internal.app.IVoiceInteractionSessionListener;
import com.android.internal.logging.MetricsLogger;
import com.android.internal.logging.nano.MetricsProto.MetricsEvent;
import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.LauncherProxyService;
import com.android.systemui.assist.AssistLogger;
import com.android.systemui.assist.AssistManager;
import com.android.systemui.assist.AssistantSessionEvent;
import com.android.systemui.assist.PhoneStateMonitor;
import com.android.systemui.assist.domain.interactor.AssistInteractor;
import com.android.systemui.assist.ui.DefaultUiController;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.model.SysUiState;
import com.android.systemui.navigationbar.NavigationModeController;
import com.android.systemui.settings.DisplayTracker;
import com.android.systemui.settings.UserTracker;
import com.android.systemui.shared.system.QuickStepContract;
import com.android.systemui.statusbar.CommandQueue;
import com.android.systemui.statusbar.policy.DeviceProvisionedController;
import com.android.systemui.topwindoweffects.data.repository.InvocationEffectEnabler;
import com.android.systemui.topwindoweffects.data.repository.InvocationEffectSetUiHintsHandler;
import com.android.systemui.user.domain.interactor.SelectedUserInteractor;
import com.android.systemui.util.settings.SecureSettings;

import com.google.android.systemui.assist.uihints.AssistantPresenceHandler;
import com.google.android.systemui.assist.uihints.GoogleDefaultUiController;
import com.google.android.systemui.assist.uihints.NgaMessageHandler;
import com.google.android.systemui.assist.uihints.NgaUiController;

import dagger.Lazy;

import java.util.Optional;

import javax.inject.Inject;

/**
 * Assist manager that switches between the next-generation assistant UI and the default one, and
 * forwards the assistant's UI hints.
 */
@SysUISingleton
public class AssistManagerGoogle extends AssistManager {
    private static final String TAG = "AssistManagerGoogle";

    private static final String SHOW_GLOBAL_ACTIONS_ACTION = "show_global_actions";

    private final NgaUiController mNgaUiController;
    private final GoogleDefaultUiController mDefaultUiController;
    private final OpaEnabledReceiver mOpaEnabledReceiver;
    private final AssistantPresenceHandler mAssistantPresenceHandler;
    private final NgaMessageHandler mNgaMessageHandler;
    private final Runnable mOnProcessBundle;
    private final Handler mUiHandler;
    private final IWindowManager mWindowManagerService;
    private final InvocationEffectSetUiHintsHandler mInvocationEffectSetUiHintsHandler;
    private final InvocationEffectEnabler mInvocationEffectEnabler;

    private UiController mUiController;
    private int mNavigationMode;
    private boolean mGoogleIsAssistant;
    private boolean mNgaIsAssistant;
    private boolean mCheckAssistantStatus = true;
    private boolean mSqueezeSetUp;

    // DisplayTracker and DefaultUiController only feed AssistManager's constructor.
    @Inject
    public AssistManagerGoogle(
            DeviceProvisionedController controller,
            Context context,
            AssistUtils assistUtils,
            NgaUiController ngaUiController,
            CommandQueue commandQueue,
            OpaEnabledReceiver opaEnabledReceiver,
            PhoneStateMonitor phoneStateMonitor,
            LauncherProxyService launcherProxyService,
            OpaEnabledDispatcher opaEnabledDispatcher,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            NavigationModeController navigationModeController,
            AssistantPresenceHandler assistantPresenceHandler,
            NgaMessageHandler ngaMessageHandler,
            Lazy<SysUiState> sysUiState,
            @Main Handler uiHandler,
            @Background Handler bgHandler,
            DisplayTracker displayTracker,
            DefaultUiController defaultUiController,
            GoogleDefaultUiController googleDefaultUiController,
            IWindowManager windowManagerService,
            AssistLogger assistLogger,
            UserTracker userTracker,
            SecureSettings secureSettings,
            SelectedUserInteractor selectedUserInteractor,
            ActivityManager activityManager,
            AssistInteractor interactor,
            WindowManager windowManager,
            InvocationEffectSetUiHintsHandler invocationEffectSetUiHintsHandler,
            InvocationEffectEnabler invocationEffectEnabler) {
        super(
                controller,
                context,
                assistUtils,
                commandQueue,
                phoneStateMonitor,
                launcherProxyService,
                sysUiState,
                defaultUiController,
                assistLogger,
                uiHandler,
                bgHandler,
                userTracker,
                displayTracker,
                secureSettings,
                selectedUserInteractor,
                activityManager,
                interactor,
                windowManager,
                Optional.of(invocationEffectEnabler));
        mUiHandler = uiHandler;
        mOpaEnabledReceiver = opaEnabledReceiver;
        addOpaEnabledListener(opaEnabledDispatcher);
        keyguardUpdateMonitor.registerCallback(
                new KeyguardUpdateMonitorCallback() {
                    @Override
                    public void onUserSwitching(int userId) {
                        mOpaEnabledReceiver.onUserSwitching(userId);
                    }
                });
        mNgaUiController = ngaUiController;
        mDefaultUiController = googleDefaultUiController;
        mUiController = googleDefaultUiController;
        mNavigationMode = navigationModeController.addListener(this::onNavigationModeChanged);
        mAssistantPresenceHandler = assistantPresenceHandler;
        mAssistantPresenceHandler.registerAssistantPresenceChangeListener(
                this::checkAssistantPresenceChange);
        mNgaMessageHandler = ngaMessageHandler;
        mOnProcessBundle =
                () -> {
                    mAssistantPresenceHandler.requestAssistantPresenceUpdate();
                    mCheckAssistantStatus = false;
                };
        mWindowManagerService = windowManagerService;
        mInvocationEffectSetUiHintsHandler = invocationEffectSetUiHintsHandler;
        mInvocationEffectEnabler = invocationEffectEnabler;
    }

    @Override
    protected void registerVoiceInteractionSessionListener() {
        mAssistUtils.registerVoiceInteractionSessionListener(
                new IVoiceInteractionSessionListener.Stub() {
                    @Override
                    public void onVoiceSessionShown() {
                        mAssistLogger.reportAssistantSessionEvent(
                                AssistantSessionEvent.ASSISTANT_SESSION_UPDATE);
                    }

                    @Override
                    public void onVoiceSessionHidden() {
                        mAssistLogger.reportAssistantSessionEvent(
                                AssistantSessionEvent.ASSISTANT_SESSION_CLOSE);
                    }

                    @Override
                    public void onVoiceSessionWindowVisibilityChanged(boolean visible) {}

                    @Override
                    public void onSetUiHints(Bundle hints) {
                        String action = hints.getString(ACTION_KEY);
                        if (SET_ASSIST_GESTURE_CONSTRAINED_ACTION.equals(action)) {
                            mSysUiState
                                    .get()
                                    .setFlag(
                                            SYSUI_STATE_ASSIST_GESTURE_CONSTRAINED,
                                            hints.getBoolean(CONSTRAINED_KEY, false))
                                    .commitUpdate();
                        } else if (SHOW_GLOBAL_ACTIONS_ACTION.equals(action)) {
                            try {
                                mWindowManagerService.showGlobalActions();
                            } catch (RemoteException e) {
                                Log.e(TAG, "showGlobalActions failed", e);
                            }
                        } else if (!mInvocationEffectSetUiHintsHandler.tryHandleSetUiHints(hints)) {
                            mNgaMessageHandler.processBundle(hints, mOnProcessBundle);
                        }
                    }

                    @Override
                    public void onSetInvocationEffectEnabled(boolean enabled) {
                        mInvocationEffectEnabler.setEnabled(enabled);
                    }
                });
    }

    @Override
    public void setAssistantOverridesRequested(int[] invocationTypes) {
        super.setAssistantOverridesRequested(invocationTypes);
        mOpaEnabledReceiver.setAssistOverrideInvocationTypes(invocationTypes);
    }

    @Override
    public void onInvocationProgress(int type, float progress) {
        if (progress == 0 || progress == 1) {
            mCheckAssistantStatus = true;
            if (type == INVOCATION_TYPE_OTHER) {
                mSqueezeSetUp =
                        Settings.Secure.getInt(
                                        mContext.getContentResolver(),
                                        Settings.Secure.ASSIST_GESTURE_SETUP_COMPLETE,
                                        0)
                                == 1;
            }
        }
        if (mCheckAssistantStatus) {
            mAssistantPresenceHandler.requestAssistantPresenceUpdate();
            mCheckAssistantStatus = false;
        }
        if (type != INVOCATION_TYPE_OTHER || mSqueezeSetUp) {
            mUiController.onInvocationProgress(type, progress);
        }
    }

    @Override
    public void onGestureCompletion(float velocity) {
        mCheckAssistantStatus = true;
        mUiController.onGestureCompletion(
                velocity / mContext.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void logStartAssistLegacy(int invocationType, int phoneState) {
        MetricsLogger.action(
                new LogMaker(MetricsEvent.ASSISTANT)
                        .setType(MetricsEvent.TYPE_OPEN)
                        .setSubtype(
                                toLoggingSubType(invocationType, phoneState)
                                        | (mAssistantPresenceHandler.isNgaAssistant() ? 1 : 0)
                                                << 8));
    }

    /** Adds a listener for the Opa enabled state and sends it the current state. */
    public void addOpaEnabledListener(OpaEnabledListener listener) {
        mOpaEnabledReceiver.addOpaEnabledListener(listener);
    }

    /** Sends the current Opa enabled state to every listener. */
    public void dispatchOpaEnabledState() {
        mOpaEnabledReceiver.dispatchOpaEnabledState();
    }

    /** Returns whether the next-generation assistant is the active assistant. */
    public boolean isActiveAssistantNga() {
        return mNgaIsAssistant;
    }

    /** Returns whether the home button animates assistant invocations (not gesture nav). */
    public boolean shouldUseHomeButtonAnimations() {
        return !QuickStepContract.isGesturalMode(mNavigationMode);
    }

    private void onNavigationModeChanged(int mode) {
        mNavigationMode = mode;
    }

    private void checkAssistantPresenceChange(boolean isGoogleAssistant, boolean isNgaAssistant) {
        if (mGoogleIsAssistant != isGoogleAssistant || mNgaIsAssistant != isNgaAssistant) {
            if (isNgaAssistant) {
                if (!mUiController.equals(mNgaUiController)) {
                    UiController oldUiController = mUiController;
                    mUiController = mNgaUiController;
                    mUiHandler.post(oldUiController::hide);
                }
            } else {
                if (!mUiController.equals(mDefaultUiController)) {
                    UiController oldUiController = mUiController;
                    mUiController = mDefaultUiController;
                    mUiHandler.post(oldUiController::hide);
                }
                mDefaultUiController.setGoogleAssistant(isGoogleAssistant);
            }
            mGoogleIsAssistant = isGoogleAssistant;
            mNgaIsAssistant = isNgaAssistant;
        }
        mCheckAssistantStatus = false;
    }
}
