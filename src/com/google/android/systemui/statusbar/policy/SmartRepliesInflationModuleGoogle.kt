/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.policy

import com.android.systemui.statusbar.policy.SmartActionInflater
import com.android.systemui.statusbar.policy.SmartReplyInflater
import com.android.systemui.statusbar.policy.SmartReplyStateInflater
import com.android.systemui.statusbar.policy.SmartReplyStateInflaterImpl
import dagger.Binds
import dagger.Module

// Replaces the AOSP SmartRepliesInflationModule; the module name is reconstructed.
@Module
interface SmartRepliesInflationModuleGoogle {
    @Binds fun bindSmartActionsInflater(impl: SmartActionInflaterImplGoogle): SmartActionInflater

    @Binds fun bindSmartReplyInflater(impl: SmartReplyInflaterImplGoogle): SmartReplyInflater

    @Binds
    fun bindsInflatedSmartRepliesProvider(
        impl: SmartReplyStateInflaterImpl
    ): SmartReplyStateInflater
}
