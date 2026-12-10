/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.domain.interactor

import android.app.ActivityTaskManager
import android.content.Context
import com.android.systemui.CoreStartable
import com.android.systemui.contextualcursor.domain.interactor.ContextualCursorInteractor
import com.android.systemui.contextualcursor.domain.interactor.ContextualCursorInteractor.EntryPointType
import com.android.systemui.contextualcursor.domain.interactor.ContextualCursorInteractor.StatusIconState
import com.android.systemui.contextualcursor.domain.interactor.GestureDetectionInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryInteractor
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.retail.domain.interactor.RetailModeInteractor
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import com.android.systemui.statusbar.policy.domain.interactor.DeviceProvisioningInteractor
import com.android.systemui.statusbar.policy.domain.interactor.UserSetupInteractor
import com.android.systemui.user.domain.interactor.UserLogoutInteractor
import com.google.android.systemui.contextualcursor.data.repository.IconStatusRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf

/** Google's contextual cursor ("Magic Pointer"). Stock CP4A ships it disabled. */
@SysUISingleton
class ContextualCursorInteractorGoogle
@Inject
constructor(
    // ??? Stock reads only activityStarter. R8 removed the other parameters, so their names are
    // reconstructed from the injected types, in stock order.
    context: Context,
    private val activityStarter: ActivityStarter,
    secureSettingsRepository: SecureSettingsRepository,
    @Application applicationScope: CoroutineScope,
    @Main mainDispatcher: CoroutineDispatcher,
    @Background backgroundDispatcher: CoroutineDispatcher,
    deviceEntryInteractor: DeviceEntryInteractor,
    deviceProvisioningInteractor: DeviceProvisioningInteractor,
    userLogoutInteractor: UserLogoutInteractor,
    userSetupInteractor: UserSetupInteractor,
    gestureDetectionInteractor: GestureDetectionInteractor,
    iconStatusRepository: IconStatusRepository,
    @Background backgroundScope: CoroutineScope,
    activityTaskManager: ActivityTaskManager,
    retailModeInteractor: RetailModeInteractor,
) : HydratedActivatable(), CoreStartable, ContextualCursorInteractor {

    private val isEnabledFlow = flowOf(false)

    val isEnabled: Boolean by isEnabledFlow.hydratedStateOf(initialValue = false)

    // ??? Stock has no caller left for these; R8 removed their bodies. The feature is disabled,
    // so there is no icon and nothing to trigger.
    override val statusIcon: StatusIconState?
        get() = null

    override fun onUserTrigger(entryPoint: EntryPointType, displayId: Int, x: Float, y: Float) {}

    override fun start() {}
}
