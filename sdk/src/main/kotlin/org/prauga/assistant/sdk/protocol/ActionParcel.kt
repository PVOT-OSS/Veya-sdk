// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import android.os.Parcelable

/** The wire form of an action; see docs/protocol.md. */
public class ActionParcel(
    @JvmField public val id: String,
    @JvmField public val name: String,
    @JvmField public val description: String,
    @JvmField public val slotNames: Array<String>,
    @JvmField public val slotKinds: Array<String>,
    @JvmField public val examples: Array<String>,
    @JvmField public val effect: Int = Protocol.EFFECT_CHANGES,
    @JvmField public val slotDetails: Array<SlotDetails> = Array(slotNames.size) { SlotDetails() },
) : Parcelable {
    /** What protocol 5 says of a slot besides its name and kind. */
    public class SlotDetails(
        @JvmField public val required: Boolean = true,
        @JvmField public val question: String? = null,
        @JvmField public val choices: Array<String> = emptyArray(),
    )

    init {
        require(slotNames.size == slotKinds.size) { "Each slot needs its kind" }
        require(slotNames.size == slotDetails.size) { "Each slot needs its details" }
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        ParcelFrame.write(dest) {
            dest.writeString(id)
            dest.writeString(name)
            dest.writeString(description)
            dest.writeStringArray(slotNames)
            dest.writeStringArray(slotKinds)
            dest.writeStringArray(examples)
            dest.writeInt(effect)
            dest.writeInt(slotDetails.size)
            slotDetails.forEach {
                dest.writeInt(if (it.required) 1 else 0)
                dest.writeString(it.question)
                dest.writeStringArray(it.choices)
            }
        }
    }

    public companion object {
        @JvmField
        public val CREATOR: Parcelable.Creator<ActionParcel> =
            object : Parcelable.Creator<ActionParcel> {
                override fun createFromParcel(source: Parcel): ActionParcel =
                    ParcelFrame.read(source) { end ->
                        val id = source.readString().orEmpty()
                        val name = source.readString().orEmpty()
                        val description = source.readString().orEmpty()
                        val names = ParcelFrame.strings(source, end) ?: EMPTY
                        val kinds = ParcelFrame.strings(source, end) ?: EMPTY
                        val examples = ParcelFrame.strings(source, end) ?: EMPTY
                        val slots = minOf(names.size, kinds.size)
                        val more = ParcelFrame.hasMore(source, end)
                        val effect = if (more) source.readInt() else Protocol.EFFECT_CHANGES
                        val details = if (more) details(source, end) else emptyList()
                        ActionParcel(
                            id,
                            name,
                            description,
                            Array(slots) { names[it] ?: "" },
                            Array(slots) { kinds[it] ?: "" },
                            Array(examples.size) { examples[it] ?: "" },
                            effect,
                            Array(slots) { details.getOrNull(it) ?: SlotDetails() },
                        )
                    }

                override fun newArray(size: Int): Array<ActionParcel?> = arrayOfNulls(size)
            }

        private fun details(source: Parcel, end: Int): List<SlotDetails> {
            val count = source.readInt().coerceIn(0, Protocol.MAX_SLOTS)
            return List(count) {
                SlotDetails(
                    required = source.readInt() != 0,
                    question = source.readString(),
                    choices = ParcelFrame.strings(source, end) ?: EMPTY,
                )
            }
        }

        private val EMPTY = emptyArray<String>()
    }
}
