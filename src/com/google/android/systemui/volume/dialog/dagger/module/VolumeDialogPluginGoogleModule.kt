/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.dialog.dagger.module

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.plugins.VolumeDialog
import com.android.systemui.volume.CsdWarningAction
import com.android.systemui.volume.dialog.dagger.VolumeDialogComponent
import com.android.systemui.volume.dialog.dagger.factory.VolumeDialogComponentFactory
import com.android.systemui.volume.dialog.shared.model.CsdWarningConfigModel
import com.android.systemui.volume.dialog.utils.VolumeTracer
import com.android.systemui.volume.dialog.utils.VolumeTracerImpl
import com.google.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides

/**
 * [com.android.systemui.volume.dialog.dagger.module.VolumeDialogPluginModule] whose sound dose
 * warning offers "Learn more" and "Undo".
 */
@Module(subcomponents = [VolumeDialogComponent::class])
interface VolumeDialogPluginGoogleModule {

    @Binds
    fun bindVolumeDialogComponentFactory(
        factory: VolumeDialogComponent.Factory
    ): VolumeDialogComponentFactory

    @Binds fun bindVolumeTracer(volumeTracer: VolumeTracerImpl): VolumeTracer

    companion object {

        private const val SOUND_DOSE_HELP_URL =
            "https://support.google.com/pixelphone?p=pixel_sounddose"

        @Provides
        fun provideCsdWarningConfigModel(@Application context: Context): CsdWarningConfigModel =
            CsdWarningConfigModel(
                listOf(
                    CsdWarningAction(
                        context.getString(R.string.learnmore_action_sounddose),
                        Intent(Intent.ACTION_VIEW, Uri.parse(SOUND_DOSE_HELP_URL)),
                        isActivity = true,
                    ),
                    CsdWarningAction(
                        context.getString(R.string.undo_action_sounddose),
                        Intent(VolumeDialog.ACTION_VOLUME_UNDO).setPackage(context.packageName),
                        isActivity = false,
                    ),
                )
            )
    }
}
