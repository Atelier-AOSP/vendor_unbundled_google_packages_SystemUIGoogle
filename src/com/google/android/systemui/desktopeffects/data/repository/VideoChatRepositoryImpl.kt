/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.desktopeffects.data.repository

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.statusbar.quickactions.av.data.repository.VideoChatRepository
import com.android.systemui.statusbar.quickactions.av.shared.model.AvCapabilityFeature
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.stateIn

@SysUISingleton
class VideoChatRepositoryImpl @Inject constructor(@Background backgroundScope: CoroutineScope) :
    VideoChatRepository {
    override val capabilities: StateFlow<Set<AvCapabilityFeature>> =
        callbackFlow<Set<AvCapabilityFeature>> {
                trySend(emptySet())
                // ??? Stock also injects a nullable IVideoChatManager (provided as null) and
                // listens to its capabilities here; R8 removed the type and the calls.
                awaitClose {}
            }
            .stateIn(backgroundScope, SharingStarted.WhileSubscribed(), emptySet())
}
