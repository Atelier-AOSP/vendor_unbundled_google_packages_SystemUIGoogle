/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.hardware.biometrics.parcelables.fingerprint;

import android.os.BadParcelableException;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * Vendor extension of the Pixel fingerprint HAL telling it whether a press is required to
 * authenticate.
 *
 * <p>Hand-written equivalent of the VINTF-stable AIDL parcelable stock links; plain AIDL sources in
 * an android_library cannot be compiled with VINTF stability.
 */
public final class PressToAuthParcelable implements Parcelable {
    public static final Parcelable.Creator<PressToAuthParcelable> CREATOR =
            new Parcelable.Creator<>() {
                @Override
                public PressToAuthParcelable createFromParcel(Parcel parcel) {
                    PressToAuthParcelable parcelable = new PressToAuthParcelable();
                    parcelable.readFromParcel(parcel);
                    return parcelable;
                }

                @Override
                public PressToAuthParcelable[] newArray(int size) {
                    return new PressToAuthParcelable[size];
                }
            };

    public boolean pressToAuthEnabled = false;

    @Override
    public int getStability() {
        return Parcelable.PARCELABLE_STABILITY_VINTF;
    }

    @Override
    public void writeToParcel(Parcel parcel, int flags) {
        int startPosition = parcel.dataPosition();
        parcel.writeInt(0);
        parcel.writeBoolean(pressToAuthEnabled);
        int endPosition = parcel.dataPosition();
        parcel.setDataPosition(startPosition);
        parcel.writeInt(endPosition - startPosition);
        parcel.setDataPosition(endPosition);
    }

    private void readFromParcel(Parcel parcel) {
        int startPosition = parcel.dataPosition();
        int size = parcel.readInt();
        try {
            if (size < 4) {
                throw new BadParcelableException("Parcelable too small");
            }
            if (parcel.dataPosition() - startPosition < size) {
                pressToAuthEnabled = parcel.readBoolean();
            }
        } finally {
            if (startPosition > Integer.MAX_VALUE - size) {
                throw new BadParcelableException("Overflow in the size of parcelable");
            }
            parcel.setDataPosition(startPosition + size);
        }
    }

    @Override
    public int describeContents() {
        return 0;
    }
}
