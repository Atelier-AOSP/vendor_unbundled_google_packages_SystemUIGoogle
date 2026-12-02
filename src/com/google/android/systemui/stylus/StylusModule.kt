/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.stylus

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.android.systemui.dagger.qualifiers.Application
import dagger.Module
import dagger.Provides
import javax.inject.Named

@Module
class StylusModule {
    @Provides
    @Named(STYLUS_SHARED_PREFERENCES)
    fun provideStylusSharedPreferences(@Application context: Context): SharedPreferences =
        context.getSharedPreferences(SHARED_PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Provides @Named(OS_VERSION) fun provideOsVersion(): Int = Build.VERSION.SDK_INT

    companion object {
        // ??? Qualifier names are not recoverable; stock passes these values directly.
        const val STYLUS_SHARED_PREFERENCES = "stylus_shared_preferences"
        const val OS_VERSION = "stylus_os_version"

        private const val SHARED_PREFERENCES_NAME = "Stylus"
    }
}
