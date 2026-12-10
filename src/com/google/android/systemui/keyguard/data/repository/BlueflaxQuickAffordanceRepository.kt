/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.data.repository

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.UserHandle
import android.provider.DeviceConfig
import android.provider.Settings
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.common.data.repository.PackageChangeRepository
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.util.DeviceConfigProxy
import com.google.android.systemui.blueflax.BlueflaxLogger
import com.google.android.systemui.keyguard.shared.flag.BlueflaxQuickAffordanceFlag
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** State of the Blueflax ambient audio capture lock screen affordance. */
interface BlueflaxQuickAffordanceRepository {
    val isFlagEnabled: StateFlow<Boolean>

    /**
     * One of [AFFORDANCE_STATE_UNAVAILABLE], [AFFORDANCE_STATE_IDLE], [AFFORDANCE_STATE_ACTIVE].
     */
    val affordanceState: StateFlow<Int>

    val isPackageAvailable: StateFlow<Boolean>

    val dynamicResources: StateFlow<BlueflaxDynamicResources?>

    fun start()

    fun toggleAmbientAudioCapture()

    companion object {
        const val AFFORDANCE_STATE_UNAVAILABLE = 0
        const val AFFORDANCE_STATE_IDLE = 1
        const val AFFORDANCE_STATE_ACTIVE = 2
    }
}

@SysUISingleton
class BlueflaxQuickAffordanceRepositoryImpl
@Inject
constructor(
    @Application private val context: Context,
    private val broadcastDispatcher: BroadcastDispatcher,
    private val packageChangeRepository: PackageChangeRepository,
    private val deviceConfigProxy: DeviceConfigProxy,
    private val logger: BlueflaxLogger,
    @Background private val backgroundScope: CoroutineScope,
) : BlueflaxQuickAffordanceRepository {

    private val _isFlagEnabled =
        MutableStateFlow(BlueflaxQuickAffordanceFlag.isEnabled(deviceConfigProxy))
    override val isFlagEnabled: StateFlow<Boolean> = _isFlagEnabled.asStateFlow()

    override val affordanceState =
        MutableStateFlow(BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_UNAVAILABLE)

    override val isPackageAvailable = MutableStateFlow(false)

    private val _dynamicResources = MutableStateFlow<BlueflaxDynamicResources?>(null)
    override val dynamicResources: StateFlow<BlueflaxDynamicResources?> =
        _dynamicResources.asStateFlow()

    private var isStarted = false

    override fun start() {
        if (isStarted) {
            return
        }
        isStarted = true
        _isFlagEnabled.value = BlueflaxQuickAffordanceFlag.isEnabled(deviceConfigProxy)
        deviceConfigProxy.addOnPropertiesChangedListener(
            DeviceConfig.NAMESPACE_SYSTEMUI,
            Executor { runnable -> backgroundScope.launch { runnable.run() } },
        ) { properties ->
            if (
                properties.namespace == DeviceConfig.NAMESPACE_SYSTEMUI &&
                    properties.keyset.contains(BlueflaxQuickAffordanceFlag.DEVICE_CONFIG_DISABLED)
            ) {
                val enabled = BlueflaxQuickAffordanceFlag.isEnabled(deviceConfigProxy)
                logger.d("DeviceConfig changed: isFlagEnabled=$enabled")
                _isFlagEnabled.value = enabled
            }
        }
        _isFlagEnabled
            .onEach { enabled ->
                if (enabled) {
                    isPackageAvailable.value = arePackagesAvailable()
                    val state =
                        Settings.Secure.getInt(
                            context.contentResolver,
                            SETTING_AFFORDANCE_STATE,
                            BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_UNAVAILABLE,
                        )
                    // As in stock, a stored active state is restored as idle.
                    affordanceState.value =
                        if (state == BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_ACTIVE) {
                            BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_IDLE
                        } else {
                            state
                        }
                    _dynamicResources.value = resolveDynamicResources()
                } else {
                    _dynamicResources.value = null
                }
            }
            .flatMapLatest { enabled ->
                if (enabled) {
                    val stateBroadcasts =
                        broadcastDispatcher
                            .broadcastFlow(
                                IntentFilter(ACTION_STATE_CHANGED),
                                UserHandle.ALL,
                                Context.RECEIVER_EXPORTED,
                                PERMISSION_AMBIENT_INDICATION,
                            ) { intent, _ ->
                                intent.getIntExtra(
                                    EXTRA_AFFORDANCE_STATE,
                                    BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_UNAVAILABLE,
                                )
                            }
                            .onEach { state ->
                                logger.d("onReceive: affordanceState=$state")
                                affordanceState.value = state
                            }
                    val packageChanges =
                        packageChangeRepository
                            .packageChanged(UserHandle.ALL)
                            .filter {
                                it.packageName == BLUEFLAX_PACKAGE ||
                                    it.packageName == AMBIENT_SERVICES_PACKAGE
                            }
                            .onEach { change ->
                                val available = arePackagesAvailable()
                                logger.d(
                                    "Package change for ${change.packageName}, available=$available"
                                )
                                isPackageAvailable.value = available
                                if (change.packageName == BLUEFLAX_PACKAGE) {
                                    _dynamicResources.value = resolveDynamicResources()
                                }
                            }
                    merge(stateBroadcasts, packageChanges)
                } else {
                    emptyFlow()
                }
            }
            .launchIn(backgroundScope)
    }

    override fun toggleAmbientAudioCapture() {
        if (!_isFlagEnabled.value) {
            return
        }
        backgroundScope.launch {
            val targetState =
                if (
                    affordanceState.value ==
                        BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_ACTIVE
                ) {
                    BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_IDLE
                } else {
                    BlueflaxQuickAffordanceRepository.AFFORDANCE_STATE_ACTIVE
                }
            logger.d(
                "toggleAmbientAudioCapture: sending toggle intent with targetState=$targetState"
            )
            val intent =
                Intent(ACTION_TOGGLE_CAPTURE)
                    .setPackage(AMBIENT_SERVICES_PACKAGE)
                    .putExtra(EXTRA_REQUESTED_AFFORDANCE_STATE, targetState)
            context.sendBroadcastAsUser(intent, UserHandle.SYSTEM, PERMISSION_AMBIENT_INDICATION)
        }
    }

    private fun arePackagesAvailable(): Boolean =
        isPackageEnabled(BLUEFLAX_PACKAGE) && isPackageEnabled(AMBIENT_SERVICES_PACKAGE)

    private fun isPackageEnabled(packageName: String): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0).applicationInfo?.enabled ?: false
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

    private fun resolveDynamicResources(): BlueflaxDynamicResources? {
        try {
            val resources = context.packageManager.getResourcesForApplication(BLUEFLAX_PACKAGE)
            val pickerLabelId =
                resources
                    .getIdentifier(
                        "blueflax_quick_affordance_picker_label",
                        "string",
                        BLUEFLAX_PACKAGE,
                    )
                    .takeIf { it != 0 }
            if (pickerLabelId == null) {
                logger.d("Dynamic resources: picker label missing in $BLUEFLAX_PACKAGE")
                return null
            }
            val pickerLabel = resources.getString(pickerLabelId)
            val idleDescId =
                resources
                    .getIdentifier(
                        "blueflax_quick_affordance_idle_desc",
                        "string",
                        BLUEFLAX_PACKAGE,
                    )
                    .takeIf { it != 0 }
            val activeDescId =
                resources
                    .getIdentifier(
                        "blueflax_quick_affordance_active_desc",
                        "string",
                        BLUEFLAX_PACKAGE,
                    )
                    .takeIf { it != 0 }
            if (idleDescId == null || activeDescId == null) {
                logger.d("Dynamic resources: content description missing in $BLUEFLAX_PACKAGE")
                return null
            }
            val idleDesc = ContentDescription.Loaded(resources.getString(idleDescId))
            val activeDesc = ContentDescription.Loaded(resources.getString(activeDescId))
            val idleIconId =
                resources
                    .getIdentifier(
                        "blueflax_quick_affordance_icon_idle",
                        "drawable",
                        BLUEFLAX_PACKAGE,
                    )
                    .takeIf { it != 0 }
            val activeIconId =
                resources
                    .getIdentifier(
                        "blueflax_quick_affordance_icon_active",
                        "drawable",
                        BLUEFLAX_PACKAGE,
                    )
                    .takeIf { it != 0 }
            if (idleIconId == null || activeIconId == null) {
                logger.d("Dynamic resources: icon resource missing in $BLUEFLAX_PACKAGE")
                return null
            }
            val idleDrawable = resources.getDrawable(idleIconId, null)?.mutate()
            val activeDrawable = resources.getDrawable(activeIconId, null)?.mutate()
            if (idleDrawable == null || activeDrawable == null) {
                logger.d("Dynamic resources: drawable inflation failed")
                return null
            }
            return BlueflaxDynamicResources(
                pickerLabel = pickerLabel,
                idleIcon = Icon.Loaded(idleDrawable, idleDesc, idleIconId, BLUEFLAX_PACKAGE),
                activeIcon = Icon.Loaded(activeDrawable, activeDesc, activeIconId, BLUEFLAX_PACKAGE),
            )
        } catch (e: Exception) {
            logger.d("Failed to resolve dynamic resources from $BLUEFLAX_PACKAGE: ${e.message}")
            return null
        }
    }

    private companion object {
        const val BLUEFLAX_PACKAGE = "com.google.android.apps.pixel.blueflax"
        const val AMBIENT_SERVICES_PACKAGE = "com.google.android.as"
        const val ACTION_STATE_CHANGED = "$BLUEFLAX_PACKAGE.action.STATE_CHANGED"
        const val ACTION_TOGGLE_CAPTURE = "$BLUEFLAX_PACKAGE.action.TOGGLE_CAPTURE"
        const val EXTRA_AFFORDANCE_STATE = "EXTRA_AFFORDANCE_STATE"
        const val EXTRA_REQUESTED_AFFORDANCE_STATE = "EXTRA_REQUESTED_AFFORDANCE_STATE"
        const val PERMISSION_AMBIENT_INDICATION =
            "com.google.android.ambientindication.permission.AMBIENT_INDICATION"
        const val SETTING_AFFORDANCE_STATE = "blueflax_affordance_state"
    }
}
