/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.chips.dagger

import com.android.systemui.statusbar.chips.ui.viewmodel.OngoingActivityChipsRefiner
import com.google.android.systemui.statusbar.chips.ui.viewmodel.GeminiLiveScreenShareMergeRefiner
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoSet

// Stock binds this from its root module; the module name is reconstructed.
@Module
interface StatusBarChipsGoogleModule {
    @Binds
    @IntoSet
    fun bindGeminiLiveScreenShareMergeRefiner(
        refiner: GeminiLiveScreenShareMergeRefiner
    ): OngoingActivityChipsRefiner
}
