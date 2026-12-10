/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.dagger

import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.concurrency.SysUIConcurrencyModule
import dagger.Module
import dagger.Provides
import java.util.concurrent.Executor
import javax.inject.Qualifier

// ??? R8 stripped the qualifier of the Quick Tap background thread; named after the thread.
@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class QuickTapBackground

@Module
interface ColumbusModule {
    companion object {
        private const val SLOW_DISPATCH_THRESHOLD_MS = 1000L
        private const val SLOW_DELIVERY_THRESHOLD_MS = 1000L

        @Provides
        @SysUISingleton
        @QuickTapBackground
        fun provideBgLooper(): Looper {
            val thread = HandlerThread("QuickTapBg", Process.THREAD_PRIORITY_BACKGROUND)
            thread.start()
            thread.looper.setSlowLogThresholdMs(
                SLOW_DISPATCH_THRESHOLD_MS,
                SLOW_DELIVERY_THRESHOLD_MS,
            )
            return thread.looper
        }

        @Provides
        @SysUISingleton
        @QuickTapBackground
        fun provideBackgroundExecutor(@QuickTapBackground looper: Looper): Executor =
            SysUIConcurrencyModule.provideBackgroundExecutor(looper)
    }
}
