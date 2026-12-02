/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.actions;

import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;

import com.android.systemui.dagger.qualifiers.Main;

import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Dismisses a firing timer. */
public final class DismissTimer extends DeskClockAction {
    @Inject
    public DismissTimer(Context context, @Main Executor executor) {
        super(context, executor);
    }

    @Override
    protected Intent createDismissIntent() {
        return new Intent(AlarmClock.ACTION_DISMISS_TIMER);
    }

    @Override
    protected String getAlertAction() {
        return "com.google.android.deskclock.action.TIMER_ALERT";
    }

    @Override
    protected String getDoneAction() {
        return "com.google.android.deskclock.action.TIMER_DONE";
    }
}
