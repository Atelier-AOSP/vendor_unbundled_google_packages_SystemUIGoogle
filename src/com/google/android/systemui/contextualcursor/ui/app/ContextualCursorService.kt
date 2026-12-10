/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.contextualcursor.ui.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.google.android.systemui.contextualcursor.aidl.IContextualCursorService
import com.google.android.systemui.contextualcursor.domain.interactor.IconStatusInteractor
import com.google.android.systemui.contextualcursor.shared.model.IconStatus
import javax.inject.Inject

/** Receives the contextual cursor status icon state. Stock CP4A rejects every bind. */
class ContextualCursorService
@Inject
constructor(private val iconStatusInteractor: IconStatusInteractor) : Service() {

    private val binder =
        object : IContextualCursorService.Stub() {
            override fun updateIconStatus(status: Int) {
                iconStatusInteractor.repository.iconStatus =
                    when (status) {
                        STATUS_INACTIVE -> IconStatus.INACTIVE
                        STATUS_WITH_DRAFT -> IconStatus.WITH_DRAFT
                        STATUS_ACTIVE -> IconStatus.ACTIVE
                        else -> {
                            Log.w(
                                TAG,
                                "Received unknown statusInt: $status, defaulting to INACTIVE",
                            )
                            IconStatus.INACTIVE
                        }
                    }
            }
        }

    override fun onBind(intent: Intent): IBinder? {
        Log.w(TAG, "onBind: reject, service disabled!")
        return null
    }

    companion object {
        private const val TAG = "ContextualCursorService"

        // ??? Names reconstructed; the values are the ones the binder maps.
        private const val STATUS_INACTIVE = 1
        private const val STATUS_WITH_DRAFT = 2
        private const val STATUS_ACTIVE = 3
    }
}
