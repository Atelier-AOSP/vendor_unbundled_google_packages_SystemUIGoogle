/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.tips.data.repository

import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.google.android.setupwizard.deviceorigin.DeviceOrigin
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** What Setup Wizard knows about the device this one was set up from. */
interface SetupWizardRepository {
    /** "android", "ios" or "unknown". */
    val sourceDeviceType: StateFlow<String>
    val sourceDeviceName: StateFlow<String>
    /** Whether the device was set up after a factory reset. */
    val isWipedOut: StateFlow<Boolean>

    suspend fun refresh()
}

@SysUISingleton
class SetupWizardRepositoryImpl
@Inject
constructor(
    @Application private val applicationContext: Context,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
) : SetupWizardRepository {
    private val _sourceDeviceType = MutableStateFlow(UNKNOWN)
    override val sourceDeviceType = _sourceDeviceType.asStateFlow()

    private val _sourceDeviceName = MutableStateFlow(UNKNOWN)
    override val sourceDeviceName = _sourceDeviceName.asStateFlow()

    private val _isWipedOut = MutableStateFlow(false)
    override val isWipedOut = _isWipedOut.asStateFlow()

    override suspend fun refresh() {
        refreshSourceDeviceType()
        refreshDeviceName()
        refreshWipedOut()
    }

    private suspend fun refreshSourceDeviceType() =
        withContext(backgroundDispatcher) {
            try {
                _sourceDeviceType.value =
                    DeviceOrigin.getString(applicationContext, KEY_SOURCE_DEVICE)!!
            } catch (e: Exception) {
                // ??? R8 stripped a log of the exception here.
            }
        }

    private suspend fun refreshDeviceName() =
        withContext(backgroundDispatcher) {
            try {
                _sourceDeviceName.value =
                    DeviceOrigin.getString(applicationContext, KEY_SOURCE_DEVICE_NAME)!!
            } catch (e: Exception) {
                // ??? R8 stripped a log of the exception here.
            }
        }

    private suspend fun refreshWipedOut() =
        withContext(backgroundDispatcher) {
            try {
                val result =
                    applicationContext.contentResolver.call(
                        DeviceOrigin.Contract.CONTENT_URI,
                        METHOD_IS_WIPED_OUT,
                        null,
                        null,
                    )
                if (result?.getBoolean(METHOD_IS_WIPED_OUT, false) == true) {
                    _isWipedOut.value = true
                }
            } catch (e: Exception) {
                // ??? R8 stripped a log of the exception here.
            }
        }

    private companion object {
        const val UNKNOWN = "unknown"
        const val KEY_SOURCE_DEVICE = "source_device"
        const val KEY_SOURCE_DEVICE_NAME = "source_device_name"
        const val METHOD_IS_WIPED_OUT = "is_wiped_out"
    }
}
