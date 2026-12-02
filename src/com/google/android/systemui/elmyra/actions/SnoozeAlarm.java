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

/** Snoozes a firing alarm. */
public final class SnoozeAlarm extends DeskClockAction {
    @Inject
    public SnoozeAlarm(Context context, @Main Executor executor) {
        super(context, executor);
    }

    @Override
    protected Intent createDismissIntent() {
        return new Intent(AlarmClock.ACTION_SNOOZE_ALARM);
    }

    @Override
    protected String getAlertAction() {
        return "com.google.android.deskclock.action.ALARM_ALERT";
    }

    @Override
    protected String getDoneAction() {
        return "com.google.android.deskclock.action.ALARM_DONE";
    }
}
