/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.gesture;

import android.provider.DeviceConfig;

import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.navigationbar.gestural.BackGestureTfClassifierProvider;
import com.android.systemui.util.DeviceConfigProxy;

import dagger.Module;
import dagger.Provides;

import javax.inject.Named;

/** Dagger module for Google-specific gesture navigation dependencies. */
@Module
public interface GestureModule {
    String BACK_GESTURE_ML_MODEL_NAME = "back_gesture_ml_model_name";

    /** Provides the machine learning model name for back gesture evaluation. */
    @Provides
    @Named(BACK_GESTURE_ML_MODEL_NAME)
    static String provideBackGestureMlModelName(DeviceConfigProxy proxy) {
        return proxy.getString(
                DeviceConfig.NAMESPACE_SYSTEMUI, BACK_GESTURE_ML_MODEL_NAME, "backgesture");
    }

    /** Provides the TensorFlow Lite back gesture classifier provider instance. */
    @Provides
    @SysUISingleton
    static BackGestureTfClassifierProvider providsBackGestureTfClassifierProvider(
            @Named(BACK_GESTURE_ML_MODEL_NAME) String modelName) {
        return new BackGestureTfClassifierProviderGoogle(modelName);
    }
}
