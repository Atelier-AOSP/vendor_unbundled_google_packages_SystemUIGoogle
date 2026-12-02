/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.assist;

import com.android.systemui.assist.AssistLogger;
import com.android.systemui.assist.AssistManager;

import com.google.android.systemui.assist.uihints.AssistantUIHintsModule;

import dagger.Binds;
import dagger.Module;

/** Replaces the AOSP assist manager and logger with the Google ones. */
@Module(includes = AssistantUIHintsModule.class)
public abstract class AssistGoogleModule {

    @Binds
    abstract AssistManager bindAssistManager(AssistManagerGoogle assistManagerGoogle);

    @Binds
    abstract AssistLogger bindAssistLogger(GoogleAssistLogger googleAssistLogger);
}
