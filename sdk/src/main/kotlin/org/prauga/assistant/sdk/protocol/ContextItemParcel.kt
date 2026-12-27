// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** The wire form of an item; see docs/protocol.md. */
public class ContextItemParcel(
    @JvmField public val id: String,
    @JvmField public val type: String,
    @JvmField public val title: String,
    @JvmField public val content: String,
    @JvmField public val timestamp: Long,
    @JvmField public val expiresAt: Long,
    @JvmField public val sensitivity: Int,
    @JvmField public val metadataKeys: Array<String>,
    @JvmField public val metadataValues: Array<String>,
    @JvmField public val link: String? = null,
) : Parcelable {
    init {
        require(metadataKeys.size == metadataValues.size) {
            "Metadata keys and values must pair up"
        }
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(id)
            dest.writeString(type)
            dest.writeString(title)
            dest.writeString(content)
            dest.writeLong(timestamp)
            dest.writeLong(expiresAt)
            dest.writeInt(sensitivity)
            dest.writeStringArray(metadataKeys)
            dest.writeStringArray(metadataValues)
            dest.writeString(link)
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<ContextItemParcel> =
            object : Parcelable.Creator<ContextItemParcel> {
                override fun createFromParcel(source: Parcel): ContextItemParcel =
                    ParcelFrame.read(source) { end ->
                        ContextItemParcel(
                            id = source.readString().orEmpty(),
                            type = source.readString().orEmpty(),
                            title = source.readString().orEmpty(),
                            content = source.readString().orEmpty(),
                            timestamp = source.readLong(),
                            expiresAt = source.readLong(),
                            sensitivity = source.readInt(),
                            metadataKeys = ParcelFrame.strings(source, end) ?: EMPTY,
                            metadataValues = ParcelFrame.strings(source, end) ?: EMPTY,
                            link = ParcelFrame.stringIfAny(source, end),
                        )
                    }

                override fun newArray(size: Int): Array<ContextItemParcel?> = arrayOfNulls(size)
            }

        private val EMPTY = emptyArray<String>()
    }
}
