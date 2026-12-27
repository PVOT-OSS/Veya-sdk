// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** The wire form of what came of a request; see docs/protocol.md (protocol 5). */
public class ActionReplyParcel(
    @JvmField public val status: Int,
    @JvmField public val text: String = "",
    @JvmField public val link: String? = null,
    @JvmField public val undo: String? = null,
    @JvmField public val options: Array<Option> = emptyArray(),
) : Parcelable {
    /** One answer to pick, and the slots it fills when picked. */
    public class Option(
        @JvmField public val label: String,
        @JvmField public val slotNames: Array<String>,
        @JvmField public val slotTexts: Array<String>,
    )

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeInt(status)
            dest.writeString(text)
            dest.writeString(link)
            dest.writeString(undo)
            dest.writeInt(options.size)
            options.forEach {
                dest.writeString(it.label)
                dest.writeStringArray(it.slotNames)
                dest.writeStringArray(it.slotTexts)
            }
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<ActionReplyParcel> =
            object : Parcelable.Creator<ActionReplyParcel> {
                override fun createFromParcel(source: Parcel): ActionReplyParcel =
                    ParcelFrame.read(source) { end ->
                        ActionReplyParcel(
                            status = source.readInt(),
                            text = source.readString().orEmpty(),
                            link = source.readString(),
                            undo = source.readString(),
                            options =
                                Array(source.readInt().coerceIn(0, Protocol.MAX_OPTIONS)) {
                                    Option(
                                        source.readString().orEmpty(),
                                        ParcelFrame.strings(source, end) ?: emptyArray(),
                                        ParcelFrame.strings(source, end) ?: emptyArray(),
                                    )
                                },
                        )
                    }

                override fun newArray(size: Int): Array<ActionReplyParcel?> = arrayOfNulls(size)
            }
    }
}
