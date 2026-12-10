// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** The wire form of a query; see docs/protocol.md. */
public class ContextQueryParcel(
    @JvmField public val text: String?,
    @JvmField public val types: Array<String>,
    @JvmField public val since: Long,
    @JvmField public val limit: Int,
) : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(text)
            dest.writeStringArray(types)
            dest.writeLong(since)
            dest.writeInt(limit)
        }
    }

    public companion object {
        public const val NO_SINCE: Long = Long.MIN_VALUE

        @JvmField
        public val CREATOR: Parcelable.Creator<ContextQueryParcel> =
            object : Parcelable.Creator<ContextQueryParcel> {
                override fun createFromParcel(source: Parcel): ContextQueryParcel =
                    ParcelFrame.read(source) { end ->
                        ContextQueryParcel(
                            text = source.readString(),
                            types = ParcelFrame.strings(source, end) ?: emptyArray(),
                            since = source.readLong(),
                            limit = source.readInt(),
                        )
                    }

                override fun newArray(size: Int): Array<ContextQueryParcel?> = arrayOfNulls(size)
            }
    }
}
