/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.selectiontoolbar.dagger

import com.android.systemui.selectiontoolbar.app.ui.SelectionToolbarActionInflater
import com.google.android.systemui.selectiontoolbar.app.ui.SelectionToolbarActionInflaterGoogle
import dagger.Binds
import dagger.Module

/** Replaces SelectionToolbarModule. */
// ??? Stock's module name is stripped.
@Module
interface SelectionToolbarGoogleModule {
    @Binds
    fun bindSelectionToolbarActionInflater(
        impl: SelectionToolbarActionInflaterGoogle
    ): SelectionToolbarActionInflater
}
