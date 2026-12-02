/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.communal.dock.setup.data

import android.accounts.Account
import android.accounts.AccountManager
import android.content.pm.UserInfo
import android.os.RemoteException
import android.provider.Settings
import android.util.Log
import com.android.systemui.common.coroutine.ChannelExt.trySendWithFailureLogging
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.SystemUser
import com.android.systemui.log.table.Diffable
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.log.table.TableRowLogger
import com.android.systemui.log.table.logDiffsForTable
import com.android.systemui.settings.UserTracker
import com.android.systemui.shared.condition.Condition
import com.android.systemui.shared.condition.Monitor
import com.android.systemui.user.data.repository.UserRepository
import com.android.systemui.util.settings.SecureSettings
import com.android.systemui.util.settings.SettingsProxyExt.observerFlow
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import com.google.android.systemui.communal.dock.dagger.DockModule
import com.google.android.systemui.communal.dock.data.DockRepository
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupModule
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.withContext

/** Dock setup state of the main user. */
interface DockSetupRepository {
    /** The setup flow to start, if any. */
    val setupType: StateFlow<SetupType>

    /** Whether the dock setup service should show its notification. */
    val showNotification: StateFlow<Boolean>

    /** Whether app updates should pause while dock setup runs. */
    val pauseAppUpdates: StateFlow<Boolean>

    enum class SetupType(val intType: Int) : Diffable<SetupType> {
        NONE(0),
        INITIAL_SETUP(1),
        RECOVERY_SETUP(2);

        override fun logDiffs(prevVal: SetupType, row: TableRowLogger) {
            if (prevVal != this) {
                row.logChange("setupType", name)
            }
        }
    }
}

@SysUISingleton
class DockSetupRepositoryImpl
@Inject
constructor(
    @Application scope: CoroutineScope,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    userRepository: UserRepository,
    private val dockRepository: DockRepository,
    private val secureSettings: SecureSettings,
    @SystemUser private val monitor: Monitor,
    @Named(DockSetupModule.DOCK_SETUP_CONDITIONS)
    private val conditions: Set<@JvmSuppressWildcards Condition>,
    @Named(DockModule.DOCK_TABLE_LOG) tableLogBuffer: TableLogBuffer,
    private val accountManager: AccountManager,
    @Named(DockSetupModule.DOCK_SETUP_ACCOUNT_TYPE) private val accountType: String?,
    private val userTracker: UserTracker,
) : DockSetupRepository {

    private val settingsState: SharedFlow<SettingsState> =
        userRepository.selectedUserInfo
            .flatMapLatest { user ->
                if (user.isMain) observeSettings(user) else flowOf(SettingsState(null, null))
            }
            .logDiffsForTable(
                tableLogBuffer,
                columnPrefix = COLUMN_PREFIX,
                initialValue = SettingsState(null, null),
            )
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 0)

    private val areConditionsMet: StateFlow<Boolean> =
        conflatedCallbackFlow {
                val callback =
                    object : Monitor.Callback {
                        override fun onConditionsChanged(allConditionsMet: Boolean) {
                            trySendWithFailureLogging(allConditionsMet, TAG, "conditions updated")
                        }
                    }
                if (DEBUG) Log.d(TAG, "subscribing to preconditions")
                val token =
                    monitor.addSubscription(
                        Monitor.Subscription.Builder(callback).addConditions(conditions).build()
                    )
                awaitClose {
                    if (DEBUG) Log.d(TAG, "unsubscribing from preconditions")
                    monitor.removeSubscription(token)
                }
            }
            .logDiffsForTable(
                tableLogBuffer,
                columnPrefix = COLUMN_PREFIX,
                columnName = "areConditionsMet",
                initialValue = conditions.isEmpty(),
            )
            .stateIn(
                scope,
                SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
                conditions.isEmpty(),
            )

    override val pauseAppUpdates: StateFlow<Boolean> =
        settingsState
            .map { it.dockSetupState == Settings.Secure.DOCK_SETUP_STARTED }
            .distinctUntilChanged()
            .logDiffsForTable(
                tableLogBuffer,
                columnPrefix = COLUMN_PREFIX,
                columnName = "pauseAppUpdates",
                initialValue = false,
            )
            .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    override val showNotification: StateFlow<Boolean> =
        settingsState
            .map { it.shouldShowNotification() }
            .distinctUntilChanged()
            .flatMapLatest { shouldShow -> if (shouldShow) areConditionsMet else flowOf(false) }
            .logDiffsForTable(
                tableLogBuffer,
                columnPrefix = COLUMN_PREFIX,
                columnName = "showNotification",
                initialValue = false,
            )
            .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    override val setupType: StateFlow<DockSetupRepository.SetupType> =
        settingsState
            .map { it.dockSetupState }
            .distinctUntilChanged()
            .map { it.toSetupType() }
            .distinctUntilChanged()
            .flatMapLatest { shouldLaunchSetupForType(it) }
            .logDiffsForTable(
                tableLogBuffer,
                columnPrefix = COLUMN_PREFIX,
                initialValue = DockSetupRepository.SetupType.NONE,
            )
            .stateIn(scope, SharingStarted.WhileSubscribed(), DockSetupRepository.SetupType.NONE)

    private fun observeSettings(user: UserInfo): Flow<SettingsState> =
        secureSettings
            .observerFlow(
                user.id,
                Settings.Secure.DOCK_SETUP_STATE,
                Settings.Secure.USER_SETUP_PERSONALIZATION_STATE,
            )
            .onStart { emit(Unit) }
            .map { readFromSettings(user) }

    private suspend fun readFromSettings(user: UserInfo): SettingsState =
        withContext(backgroundDispatcher) {
            SettingsState(
                secureSettings.getIntForUser(
                    Settings.Secure.DOCK_SETUP_STATE,
                    Settings.Secure.DOCK_SETUP_NOT_STARTED,
                    user.id,
                ),
                secureSettings.getIntForUser(
                    Settings.Secure.USER_SETUP_PERSONALIZATION_STATE,
                    Settings.Secure.USER_SETUP_PERSONALIZATION_NOT_STARTED,
                    user.id,
                ),
            )
        }

    private fun SettingsState.shouldShowNotification(): Boolean =
        (dockSetupState == Settings.Secure.DOCK_SETUP_STARTED ||
            dockSetupState == Settings.Secure.DOCK_SETUP_PROMPTED) &&
            setupPersonalization == Settings.Secure.USER_SETUP_PERSONALIZATION_COMPLETE

    private fun Int?.toSetupType(): DockSetupRepository.SetupType =
        when (this) {
            Settings.Secure.DOCK_SETUP_NOT_STARTED -> DockSetupRepository.SetupType.INITIAL_SETUP
            Settings.Secure.DOCK_SETUP_INCOMPLETE,
            Settings.Secure.DOCK_SETUP_TIMED_OUT -> DockSetupRepository.SetupType.RECOVERY_SETUP
            else -> DockSetupRepository.SetupType.NONE
        }

    private fun shouldLaunchSetupForType(
        setupType: DockSetupRepository.SetupType
    ): Flow<DockSetupRepository.SetupType> {
        if (setupType == DockSetupRepository.SetupType.NONE) {
            return flowOf(DockSetupRepository.SetupType.NONE)
        }
        return dockRepository.docked.withIndex().flatMapLatest { (index, docked) ->
            // Recovery setup only starts on a new dock event, not on the dock state at start.
            val shouldLaunch =
                docked && (setupType != DockSetupRepository.SetupType.RECOVERY_SETUP || index > 0)
            if (shouldLaunch && userContainsAccount()) {
                evaluateConditions(setupType)
            } else {
                flowOf(DockSetupRepository.SetupType.NONE)
            }
        }
    }

    private fun evaluateConditions(
        setupType: DockSetupRepository.SetupType
    ): Flow<DockSetupRepository.SetupType> = areConditionsMet.mapLatest { met ->
        if (met) setupType else DockSetupRepository.SetupType.NONE
    }

    private suspend fun userContainsAccount(): Boolean = getAccountsByTypeAsUser().isNotEmpty()

    private suspend fun getAccountsByTypeAsUser(): Array<Account> =
        withContext(backgroundDispatcher) {
            try {
                accountManager.getAccountsByTypeAsUser(accountType, userTracker.userHandle)
            } catch (e: RemoteException) {
                Log.e(TAG, "Error: Unable to get accounts", e)
                emptyArray()
            }
        }

    private data class SettingsState(val dockSetupState: Int?, val setupPersonalization: Int?) :
        Diffable<SettingsState> {

        override fun logDiffs(prevVal: SettingsState, row: TableRowLogger) {
            if (prevVal.dockSetupState != dockSetupState) {
                row.logChange("dockSetupState", dockSetupState?.toString())
            }
            if (prevVal.setupPersonalization != setupPersonalization) {
                row.logChange("setupPersonalization", setupPersonalization?.toString())
            }
        }

        override fun logFull(row: TableRowLogger) {
            row.logChange("dockSetupState", dockSetupState?.toString())
            row.logChange("setupPersonalization", setupPersonalization?.toString())
        }
    }

    private companion object {
        const val TAG = "DockSetupRepository"
        val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        const val COLUMN_PREFIX = "setup"
    }
}
