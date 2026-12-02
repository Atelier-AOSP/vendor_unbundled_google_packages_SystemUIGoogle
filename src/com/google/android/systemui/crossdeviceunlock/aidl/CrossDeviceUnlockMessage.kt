/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.crossdeviceunlock.aidl

import android.app.PendingIntent
import android.graphics.Bitmap
import android.os.Parcel
import android.os.Parcelable
import android.text.TextUtils

data class CrossDeviceUnlockMessage(
    val title: CharSequence?,
    val icon: Bitmap?,
    val action: String?,
    val actionIntent: PendingIntent?,
    val timeout: Int,
) : Parcelable {

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        TextUtils.writeToParcel(title, dest, 0)
        dest.writeParcelable(icon, flags)
        dest.writeString(action)
        dest.writeParcelable(actionIntent, flags)
        dest.writeInt(timeout)
    }

    companion object CREATOR : Parcelable.Creator<CrossDeviceUnlockMessage> {
        override fun createFromParcel(source: Parcel): CrossDeviceUnlockMessage =
            CrossDeviceUnlockMessage(
                title = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(source),
                icon = source.readParcelable(Bitmap::class.java.classLoader, Bitmap::class.java),
                action = source.readString(),
                actionIntent =
                    source.readParcelable(
                        PendingIntent::class.java.classLoader,
                        PendingIntent::class.java,
                    ),
                timeout = source.readInt(),
            )

        override fun newArray(size: Int): Array<CrossDeviceUnlockMessage?> = arrayOfNulls(size)
    }
}
