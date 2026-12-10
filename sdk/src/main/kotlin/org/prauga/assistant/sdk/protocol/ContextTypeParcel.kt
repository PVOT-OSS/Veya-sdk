// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** The wire form of a kind of item and its words; see docs/protocol.md. */
public class ContextTypeParcel(
    @JvmField public val id: String,
    @JvmField public val label: String,
    @JvmField public val synonyms: Array<String>,
    @JvmField public val flagKeys: Array<String>,
    @JvmField public val flagSynonyms: Array<Array<String>>,
) : Parcelable {
    init {
        require(flagKeys.size == flagSynonyms.size) { "Each flag needs its synonyms" }
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(id)
            dest.writeString(label)
            dest.writeStringArray(synonyms)
            dest.writeInt(flagKeys.size)
            for (i in flagKeys.indices) {
                dest.writeString(flagKeys[i])
                dest.writeStringArray(flagSynonyms[i])
            }
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<ContextTypeParcel> =
            object : Parcelable.Creator<ContextTypeParcel> {
                override fun createFromParcel(source: Parcel): ContextTypeParcel =
                    ParcelFrame.read(source) { end ->
                        val id = source.readString().orEmpty()
                        val label = source.readString().orEmpty()
                        val synonyms = ParcelFrame.strings(source, end) ?: emptyArray()
                        val count = source.readInt().coerceIn(0, Protocol.MAX_FLAGS)
                        val keys = Array(count) { "" }
                        val words = Array(count) { emptyArray<String>() }
                        for (i in 0 until count) {
                            keys[i] = source.readString().orEmpty()
                            words[i] = ParcelFrame.strings(source, end) ?: emptyArray()
                        }
                        ContextTypeParcel(id, label, synonyms, keys, words)
                    }

                override fun newArray(size: Int): Array<ContextTypeParcel?> = arrayOfNulls(size)
            }
    }
}
