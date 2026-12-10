/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot;

import com.android.internal.logging.UiEvent;
import com.android.internal.logging.UiEventLogger;

/** Screenshot UI events of the Remember chip. */
public enum ScreenshotEventGoogle implements UiEventLogger.UiEventEnum {
    @UiEvent(doc = "The Remember chip was shown on the screenshot shelf")
    SCREENSHOT_REMEMBER_SHOWN(2981),
    @UiEvent(doc = "The Remember chip was tapped")
    SCREENSHOT_REMEMBER_TAPPED(2971),
    @UiEvent(doc = "Pearl updated the Remember chip label")
    SCREENSHOT_REMEMBER_LABEL_UPDATED(2972);

    private final int mId;

    ScreenshotEventGoogle(int id) {
        mId = id;
    }

    @Override
    public int getId() {
        return mId;
    }
}
