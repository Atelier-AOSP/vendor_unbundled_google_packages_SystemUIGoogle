/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.dagger

import android.app.Service
import com.android.systemui.CoreStartable
import com.android.systemui.contextualcursor.domain.interactor.ContextualCursorInteractor
import com.google.android.systemui.contextualcursor.domain.interactor.ContextualCursorInteractorGoogle
import com.google.android.systemui.contextualcursor.ui.app.ContextualCursorService
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

// ??? Stock's module name is stripped.
@Module
interface ContextualCursorGoogleModule {
    @Binds
    @IntoMap
    @ClassKey(ContextualCursorInteractorGoogle::class)
    fun bindContextualCursorInteractorStartable(
        interactor: ContextualCursorInteractorGoogle
    ): CoreStartable

    @Binds
    fun bindContextualCursorInteractor(
        interactor: ContextualCursorInteractorGoogle
    ): ContextualCursorInteractor

    @Binds
    @IntoMap
    @ClassKey(ContextualCursorService::class)
    fun bindContextualCursorService(service: ContextualCursorService): Service
}
