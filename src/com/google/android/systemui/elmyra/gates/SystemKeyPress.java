/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.gates;

import android.content.res.Resources;
import android.view.KeyEvent;

import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.statusbar.CommandQueue;
import com.android.systemui.util.concurrency.DelayableExecutor;

import com.google.android.systemui.elmyra.ElmyraModule;
import com.google.android.systemui.res.R;

import javax.inject.Inject;
import javax.inject.Named;

/** Blocks the gesture briefly after a volume or power key press. */
public final class SystemKeyPress extends TransientGate {
    private final int[] mBlockingKeys;
    private final CommandQueue mCommandQueue;
    private final CommandQueue.Callbacks mCommandQueueCallbacks =
            new CommandQueue.Callbacks() {
                @Override
                public void handleSystemKey(KeyEvent event) {
                    for (int key : mBlockingKeys) {
                        if (key == event.getKeyCode()) {
                            block();
                            return;
                        }
                    }
                }
            };

    @Inject
    public SystemKeyPress(
            @Main Resources resources,
            @Main DelayableExecutor executor,
            @Named(ElmyraModule.SYSTEM_KEY_GATE_DURATION) int gateDuration,
            CommandQueue commandQueue) {
        super(executor, gateDuration);
        mBlockingKeys = resources.getIntArray(R.array.elmyra_blocking_system_keys);
        mCommandQueue = commandQueue;
    }

    @Override
    protected void onActivate() {
        mCommandQueue.addCallback(mCommandQueueCallbacks);
    }

    @Override
    protected void onDeactivate() {
        mCommandQueue.removeCallback(mCommandQueueCallbacks);
    }
}
