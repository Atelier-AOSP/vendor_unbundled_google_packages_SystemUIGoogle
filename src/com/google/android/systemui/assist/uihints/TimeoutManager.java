/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import com.android.systemui.assist.AssistManager;
import com.android.systemui.dagger.SysUISingleton;

import dagger.Lazy;

import javax.inject.Inject;

/**
 * Assistant session timeout.
 *
 * <p>Stock still binds this, but no CP2A message arms the timeout, so R8 removed everything but its
 * construction.
 */
@SysUISingleton
public class TimeoutManager {

    @Inject
    TimeoutManager(Lazy<AssistManager> assistManager) {}
}
