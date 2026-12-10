/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.domain.interactor

import com.android.systemui.dagger.SysUISingleton
import com.google.android.systemui.contextualcursor.data.repository.IconStatusRepository
import javax.inject.Inject

@SysUISingleton class IconStatusInteractor @Inject constructor(val repository: IconStatusRepository)
