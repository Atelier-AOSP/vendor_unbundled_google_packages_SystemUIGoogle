/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dagger

import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import dagger.Module
import dagger.Provides
import javax.inject.Named

// ??? Stock's module name is stripped; only providesSupportsGeminiIntelligence survives.
@Module
object GeminiIntelligenceModule {
    // ??? The qualifier name is not recoverable.
    const val SUPPORTS_GEMINI_INTELLIGENCE = "supports_gemini_intelligence"

    private const val FEATURE_GEMINI_INTELLIGENCE_EXPERIENCE =
        "com.google.android.feature.GEMINI_INTELLIGENCE_EXPERIENCE"

    @Provides
    @SysUISingleton
    @Named(SUPPORTS_GEMINI_INTELLIGENCE)
    fun providesSupportsGeminiIntelligence(context: Context): Boolean =
        context.packageManager.hasSystemFeature(FEATURE_GEMINI_INTELLIGENCE_EXPERIENCE)
}
