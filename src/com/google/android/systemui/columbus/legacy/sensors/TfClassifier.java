/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.util.Log;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class TfClassifier {
    private static final String TAG = "Columbus";

    private Interpreter mInterpreter;

    public TfClassifier(AssetManager assetManager, String assetFileName) {
        // Stock leaves the descriptor and channel open; closing them once mapped is harmless.
        try (AssetFileDescriptor fd = assetManager.openFd(assetFileName);
                FileChannel channel = new FileInputStream(fd.getFileDescriptor()).getChannel()) {
            mInterpreter =
                    new Interpreter(
                            channel.map(
                                    FileChannel.MapMode.READ_ONLY,
                                    fd.getStartOffset(),
                                    fd.getDeclaredLength()));
            Log.d(TAG, "tflite file loaded: " + assetFileName);
        } catch (Exception e) {
            Log.d(TAG, "load tflite file error: " + assetFileName);
            Log.e(TAG, "tflite file:" + e);
        }
    }

    /** Returns the class scores for {@code input}, or an empty list if no model is loaded. */
    public ArrayList<ArrayList<Float>> predict(ArrayList<Float> input, int numClasses) {
        if (mInterpreter == null) {
            return new ArrayList<>();
        }
        float[][][][] inputs = new float[1][input.size()][1][1];
        for (int i = 0; i < input.size(); i++) {
            inputs[0][i][0][0] = input.get(i);
        }
        Map<Integer, Object> outputs = new HashMap<>();
        outputs.put(0, new float[1][numClasses]);
        mInterpreter.runForMultipleInputsOutputs(new Object[] {inputs}, outputs);
        float[][] output = (float[][]) outputs.get(0);
        ArrayList<Float> scores = new ArrayList<>();
        for (int i = 0; i < numClasses; i++) {
            scores.add(output[0][i]);
        }
        ArrayList<ArrayList<Float>> results = new ArrayList<>();
        results.add(scores);
        return results;
    }
}
