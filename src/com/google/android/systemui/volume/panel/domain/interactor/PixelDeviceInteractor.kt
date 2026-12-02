/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.domain.interactor

import com.android.systemui.volume.domain.interactor.AudioOutputInteractor
import com.android.systemui.volume.domain.model.AudioOutputDevice
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Splits the active Bluetooth media device into Pixel Buds and other devices. */
@VolumePanelScope
class PixelDeviceInteractor
@Inject
constructor(@VolumePanelScope scope: CoroutineScope, audioOutputInteractor: AudioOutputInteractor) {

    val activePixelBluetoothMediaDevice: StateFlow<AudioOutputDevice.Bluetooth?> =
        audioOutputInteractor.currentAudioDevice
            .map { device ->
                (device as? AudioOutputDevice.Bluetooth)?.takeIf { isPixelDevice(it) }
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    val activeNonPixelBluetoothMediaDevice: StateFlow<AudioOutputDevice.Bluetooth?> =
        audioOutputInteractor.currentAudioDevice
            .map { device ->
                (device as? AudioOutputDevice.Bluetooth)?.takeUnless { isPixelDevice(it) }
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private fun isPixelDevice(device: AudioOutputDevice.Bluetooth): Boolean =
        device.cachedBluetoothDevice.device?.uuids?.any { it.uuid in MAESTRO_UUIDS } == true

    private companion object {
        val MAESTRO_UUIDS: List<UUID> =
            listOf(
                UUID.fromString("3a046f6d-24d2-7655-6534-0d7ecb759709"),
                UUID.fromString("099775cb-7e0d-3465-5576-d2246d6f043a"),
                UUID.fromString("25e97ff7-24ce-4c4c-8951-f764a708f7b5"),
                UUID.fromString("b5f708a7-64f7-5189-4c4c-ce24f77fe925"),
            )
    }
}
