/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

/** Three-channel low-pass filter. */
// ??? As with Lowpass1C, R8 inlined its members to nothing; only the channel filters remain.
public class Lowpass3C extends Lowpass1C {
    private final Lowpass1C mLowpassX = new Lowpass1C();
    private final Lowpass1C mLowpassY = new Lowpass1C();
    private final Lowpass1C mLowpassZ = new Lowpass1C();
}
