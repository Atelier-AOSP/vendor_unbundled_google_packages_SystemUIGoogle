/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.face;

interface IBlockingUi {
    @JavaDerive(equals=true, toString=true)
    parcelable StartIlluminationArgs {
        float nits;
        int dominantColor;
        float alpha = 0.88f;
        int rampSpeedMs = 600;
    }

    @JavaDerive(equals=true, toString=true)
    parcelable StartIlluminationResponse {
        long startedMs;
        long finishedMs;
    }

    // ??? Parameter name: no stock binary keeps it.
    StartIlluminationResponse startIllumination(in StartIlluminationArgs args);

    void cancelIllumination();
}
