/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

/** Work launched in [CoroutineScopeCoreStartable]'s main scope once SystemUI starts. */
interface CoroutineInitializer {
    // ??? Stock binds no implementation, so R8 removed this method and its name.
    suspend fun initialize()
}
