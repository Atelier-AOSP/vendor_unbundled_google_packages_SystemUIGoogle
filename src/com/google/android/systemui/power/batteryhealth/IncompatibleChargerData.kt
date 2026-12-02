/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.power.batteryhealth

import android.os.Parcel
import android.os.Parcelable
import com.google.android.systemui.power.DumpUtils

data class IncompatibleChargerData(
    val isIncompatibleCharger: Boolean,
    val lastCompatibleChargerTime: Long,
    val lastIncompatibleChargerTime: Long,
) : Parcelable {

    override fun describeContents(): Int = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeBoolean(isIncompatibleCharger)
        parcel.writeLong(lastCompatibleChargerTime)
        parcel.writeLong(lastIncompatibleChargerTime)
    }

    override fun toString(): String =
        "isIncompatibleCharger: $isIncompatibleCharger, " +
            "lastCompatibleChargerTime: " +
            "${DumpUtils.toReadableDateTime(lastCompatibleChargerTime)}, " +
            "lastIncompatibleChargerTime: " +
            DumpUtils.toReadableDateTime(lastIncompatibleChargerTime)

    companion object CREATOR : Parcelable.Creator<IncompatibleChargerData> {
        override fun createFromParcel(parcel: Parcel): IncompatibleChargerData =
            IncompatibleChargerData(parcel.readBoolean(), parcel.readLong(), parcel.readLong())

        override fun newArray(size: Int): Array<IncompatibleChargerData?> = arrayOfNulls(size)
    }
}
