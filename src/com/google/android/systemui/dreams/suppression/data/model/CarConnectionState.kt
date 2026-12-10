/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.model

sealed interface CarConnectionState {
    data object Connected : CarConnectionState

    data object Disconnected : CarConnectionState
}
