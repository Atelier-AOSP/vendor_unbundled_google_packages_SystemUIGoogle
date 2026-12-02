/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors

/** Three-channel low-pass filter. */
// ??? As with Lowpass1C, R8 inlined its members to nothing; only the channel filters remain.
class Lowpass3C : Lowpass1C() {
    val lowpassX = Lowpass1C()
    val lowpassY = Lowpass1C()
    val lowpassZ = Lowpass1C()
}
