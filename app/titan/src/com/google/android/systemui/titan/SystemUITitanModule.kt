/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.titan

import com.android.systemui.CoreStartable
import com.android.systemui.complication.DreamHomeControlsComplication
import com.android.systemui.complication.SmartSpaceComplication
import com.android.systemui.display.dagger.SystemUIDisplaySubcomponent
import com.android.systemui.dock.DockManager
import com.android.systemui.media.dream.MediaDreamSentinel
import com.android.systemui.statusbar.quickactions.media.MediaControlChipStartable
import com.google.android.systemui.communal.dock.CommunalDockManager
import com.google.android.systemui.communal.dock.DockMonitor
import com.google.android.systemui.communal.dock.dagger.DockModule
import com.google.android.systemui.communal.dock.setup.DockSetupPrimer
import com.google.android.systemui.communal.dock.setup.dagger.DockSetupModule
import com.google.android.systemui.communal.minmode.dagger.CommunalMinModeManagerModule
import com.google.android.systemui.keyboard.education.KeyboardEducationStartable
import com.google.android.systemui.stylus.StylusBluetoothPowerStartable
import com.google.android.systemui.stylus.StylusListener
import com.google.android.systemui.stylus.StylusModule
import com.google.android.systemui.stylus.education.StylusEducationStartable
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

/**
 * Tablet bindings on top of SystemUIGoogleModule: the display subcomponent, the dock, minmode, and
 * the startables only stock SystemUITitan runs (dream complications, the media control chip, stylus
 * and keyboard education).
 */
@Module(
    includes =
        [
            CommunalMinModeManagerModule::class,
            DockModule::class,
            DockSetupModule::class,
            StylusModule::class,
        ],
    subcomponents = [SystemUITitanDisplaySubcomponent::class],
)
interface SystemUITitanModule {
    @Binds
    fun bindSystemUIDisplaySubcomponentFactory(
        factory: SystemUITitanDisplaySubcomponent.Factory
    ): SystemUIDisplaySubcomponent.Factory

    @Binds fun bindDockManager(dockManager: CommunalDockManager): DockManager

    @Binds
    @IntoMap
    @ClassKey(DockMonitor::class)
    fun bindDockMonitor(dockMonitor: DockMonitor): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(DockSetupPrimer::class)
    fun bindDockSetupPrimer(dockSetupPrimer: DockSetupPrimer): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(DreamHomeControlsComplication.Registrant::class)
    fun bindDreamHomeControlsComplicationRegistrant(
        registrant: DreamHomeControlsComplication.Registrant
    ): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(KeyboardEducationStartable::class)
    fun bindKeyboardEducationStartable(startable: KeyboardEducationStartable): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(MediaControlChipStartable::class)
    fun bindMediaControlChipStartable(startable: MediaControlChipStartable): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(MediaDreamSentinel::class)
    fun bindMediaDreamSentinel(sentinel: MediaDreamSentinel): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(SmartSpaceComplication.Registrant::class)
    fun bindSmartSpaceComplicationRegistrant(
        registrant: SmartSpaceComplication.Registrant
    ): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(StylusBluetoothPowerStartable::class)
    fun bindStylusBluetoothPowerStartable(startable: StylusBluetoothPowerStartable): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(StylusEducationStartable::class)
    fun bindStylusEducationStartable(startable: StylusEducationStartable): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(StylusListener::class)
    fun bindStylusListener(listener: StylusListener): CoreStartable
}
