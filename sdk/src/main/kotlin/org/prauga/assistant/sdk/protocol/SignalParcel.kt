// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** Something that just happened in an app, pushed to Veya (protocol 4). */
public class SignalParcel(
    @JvmField public val type: String,
    @JvmField public val itemId: String,
    @JvmField public val timestamp: Long,
    @JvmField public val sensitivity: Int,
    @JvmField public val title: String?,
    @JvmField public val notify: Boolean,
    @JvmField public val link: String? = null,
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
            dest.writeString(link)
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<SignalParcel> =
            object : Parcelable.Creator<SignalParcel> {
                override fun createFromParcel(source: Parcel): SignalParcel =
                    ParcelFrame.read(source) { end ->
                        SignalParcel(
                            type = source.readString().orEmpty(),
                            itemId = source.readString().orEmpty(),
                            timestamp = source.readLong(),
                            sensitivity = source.readInt(),
                            title = source.readString(),
                            notify = source.readInt() != 0,
                            link = ParcelFrame.stringIfAny(source, end),
                        )
                    }

                override fun newArray(size: Int): Array<SignalParcel?> = arrayOfNulls(size)
            }
    }
}
