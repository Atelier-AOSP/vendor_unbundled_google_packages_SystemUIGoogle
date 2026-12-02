/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.dagger

import com.android.systemui.dreams.suppression.data.repository.ActivityRecognitionRepository
import com.google.android.systemui.dreams.suppression.data.repository.ActivityRecognitionCHRERepository
import dagger.Binds
import dagger.Module

// Stock binds this in place of the AOSP NoOpActivityRecognitionModule; the module name is
// reconstructed.
@Module
interface ActivityRecognitionCHREModule {
    @Binds
    fun bindActivityRecognitionRepository(
        impl: ActivityRecognitionCHRERepository
    ): ActivityRecognitionRepository
}
