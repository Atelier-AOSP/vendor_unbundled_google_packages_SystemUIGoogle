/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.hardware.input.InputManager;
import android.hardware.input.InputManagerGlobal;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import com.android.systemui.dagger.SysUISingleton;

import javax.inject.Inject;

/** Injects a back key press when the assistant asks for {@code go_back}. */
@SysUISingleton
public class GoBackHandler implements NgaMessageHandler.GoBackListener {

    @Inject
    GoBackHandler() {}

    @Override
    public void onGoBack() {
        injectBackKeyEvent(KeyEvent.ACTION_DOWN);
        injectBackKeyEvent(KeyEvent.ACTION_UP);
    }

    private static void injectBackKeyEvent(int action) {
        long when = SystemClock.uptimeMillis();
        KeyEvent event =
                new KeyEvent(
                        when,
                        when,
                        action,
                        KeyEvent.KEYCODE_BACK,
                        0 /* repeat */,
                        0 /* metaState */,
                        KeyCharacterMap.VIRTUAL_KEYBOARD,
                        0 /* scancode */,
                        KeyEvent.FLAG_FROM_SYSTEM | KeyEvent.FLAG_VIRTUAL_HARD_KEY,
                        InputDevice.SOURCE_KEYBOARD);
        InputManagerGlobal.getInstance()
                .injectInputEvent(event, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
    }
}
