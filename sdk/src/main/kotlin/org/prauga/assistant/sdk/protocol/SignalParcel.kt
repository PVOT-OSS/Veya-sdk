// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** Something that just happened in an app, pushed to Veya (protocol 4). */
class SignalParcel(
    @JvmField val type: String,
    @JvmField val itemId: String,
    @JvmField val timestamp: Long,
    @JvmField val sensitivity: Int,
    @JvmField val title: String?,
    @JvmField val notify: Boolean,
) : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(type)
            dest.writeString(itemId)
            dest.writeLong(timestamp)
            dest.writeInt(sensitivity)
            dest.writeString(title)
            dest.writeInt(if (notify) 1 else 0)
        }
    }

    companion object {
        @JvmField
        val CREATOR =
            object : Parcelable.Creator<SignalParcel> {
                override fun createFromParcel(source: Parcel): SignalParcel =
                    ParcelFrame.read(source) {
                        SignalParcel(
                            type = source.readString().orEmpty(),
                            itemId = source.readString().orEmpty(),
                            timestamp = source.readLong(),
                            sensitivity = source.readInt(),
                            title = source.readString(),
                            notify = source.readInt() != 0,
                        )
                    }

                override fun newArray(size: Int): Array<SignalParcel?> = arrayOfNulls(size)
            }
    }
}
