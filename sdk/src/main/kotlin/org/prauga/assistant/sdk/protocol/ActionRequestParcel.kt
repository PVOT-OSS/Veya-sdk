// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/**
 * The wire form of a request to run an action, or to undo one when [undo] is set (protocol 5).
 * `slotTexts[i]` is what the user said for `slotNames[i]`, `slotValues[i]` what Veya read in it,
 * empty when nothing.
 */
public class ActionRequestParcel(
    @JvmField public val id: String,
    @JvmField public val actionId: String,
    @JvmField public val slotNames: Array<String>,
    @JvmField public val slotTexts: Array<String>,
    @JvmField public val slotValues: Array<String>,
    @JvmField public val confirmed: Boolean = false,
    @JvmField public val undo: String? = null,
) : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(id)
            dest.writeString(actionId)
            dest.writeStringArray(slotNames)
            dest.writeStringArray(slotTexts)
            dest.writeStringArray(slotValues)
            dest.writeInt(if (confirmed) 1 else 0)
            dest.writeString(undo)
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<ActionRequestParcel> =
            object : Parcelable.Creator<ActionRequestParcel> {
                override fun createFromParcel(source: Parcel): ActionRequestParcel =
                    ParcelFrame.read(source) { end ->
                        ActionRequestParcel(
                            id = source.readString().orEmpty(),
                            actionId = source.readString().orEmpty(),
                            slotNames = ParcelFrame.strings(source, end) ?: emptyArray(),
                            slotTexts = ParcelFrame.strings(source, end) ?: emptyArray(),
                            slotValues = ParcelFrame.strings(source, end) ?: emptyArray(),
                            confirmed = source.readInt() != 0,
                            undo = source.readString(),
                        )
                    }

                override fun newArray(size: Int): Array<ActionRequestParcel?> = arrayOfNulls(size)
            }
    }
}
