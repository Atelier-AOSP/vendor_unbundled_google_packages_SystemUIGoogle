/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist.uihints;

import android.view.ViewGroup;

import com.android.systemui.dagger.SysUISingleton;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import dagger.multibindings.IntoSet;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import javax.inject.Named;

/** Bindings for the assistant UI hints. */
@Module
public abstract class AssistantUIHintsModule {
    public static final String OVERLAY_UI_HOST_PARENT_VIEW_GROUP =
            "overlay_ui_host_parent_view_group";

    @Provides
    @SysUISingleton
    @Named(OVERLAY_UI_HOST_PARENT_VIEW_GROUP)
    static ViewGroup provideParentViewGroup(OverlayUiHost overlayUiHost) {
        return overlayUiHost.getParent();
    }

    @Provides
    @ElementsIntoSet
    static Set<NgaMessageHandler.ConfigInfoListener> provideConfigInfoListeners(
            AssistantPresenceHandler assistantPresenceHandler,
            CapabilitiesCallbackHandler capabilitiesCallbackHandler) {
        return new HashSet<>(Arrays.asList(assistantPresenceHandler, capabilitiesCallbackHandler));
    }

    @Binds
    @IntoSet
    abstract NgaMessageHandler.GoBackListener bindGoBackListener(GoBackHandler goBackHandler);

    @Binds
    @IntoSet
    abstract NgaMessageHandler.SwipeListener bindSwipeListener(SwipeHandler swipeHandler);

    @Binds
    @IntoSet
    abstract NgaMessageHandler.NavBarVisibilityListener bindNavBarVisibilityListener(
            NavBarFadeController navBarFadeController);
}
