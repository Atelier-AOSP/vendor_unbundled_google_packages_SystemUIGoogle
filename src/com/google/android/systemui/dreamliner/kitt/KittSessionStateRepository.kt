/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreamliner.kitt

import kotlinx.coroutines.flow.Flow

/** Dreamliner charging session state shared with the Dreamliner app through Secure settings. */
interface KittSessionStateRepository {
    /**
     * Emits whether the Dreamliner service binding should be paused for [userId]: the charging
     * session is active, Dreamliner is ready for a temporary unbind and the keyguard is
     * dismissible.
     */
    fun createShouldPauseFlow(userId: Int): Flow<Boolean>

    fun setDreamlinerChargingSessionActive(userId: Int)

    fun clearDreamlinerChargingSessionActive(userId: Int)

    fun clearReadyForTemporaryUnbindState(userId: Int)
}
