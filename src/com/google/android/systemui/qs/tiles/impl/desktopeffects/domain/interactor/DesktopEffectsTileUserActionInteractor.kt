/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.tiles.impl.desktopeffects.domain.interactor

import com.android.systemui.animation.Expandable
import com.android.systemui.qs.tiles.base.domain.interactor.QSTileUserActionInteractor
import com.android.systemui.qs.tiles.base.domain.model.QSTileInput
import com.android.systemui.qs.tiles.base.shared.model.QSTileUserAction
import com.android.systemui.statusbar.quickactions.av.shared.model.DesktopEffectModel
import com.google.android.systemui.qs.tiles.impl.desktopeffects.dialog.DesktopEffectsDialogDelegate
import javax.inject.Inject

/** Opens the desktop effects dialog on click. */
class DesktopEffectsTileUserActionInteractor
@Inject
constructor(private val desktopEffectsDialogDelegate: DesktopEffectsDialogDelegate) :
    QSTileUserActionInteractor<DesktopEffectModel> {

    override suspend fun handleInput(input: QSTileInput<DesktopEffectModel>) {
        when (val action = input.action) {
            is QSTileUserAction.Click -> handleClick(input.user.identifier, action.expandable)
            is QSTileUserAction.LongClick,
            is QSTileUserAction.ToggleClick -> {}
        }
    }

    suspend fun handleClick(userId: Int, expandable: Expandable?) {
        desktopEffectsDialogDelegate.showDialog(userId, expandable)
    }
}
