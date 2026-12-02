/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import com.android.systemui.dagger.SysUISingleton;

import javax.inject.Inject;

/**
 * Holds the velocity of the last completed invocation gesture.
 *
 * <p>Stock still binds this, but nothing reads the velocity in CP2A, so R8 removed everything but
 * its construction.
 */
@SysUISingleton
public class FlingVelocityWrapper {

    @Inject
    FlingVelocityWrapper() {}
}
