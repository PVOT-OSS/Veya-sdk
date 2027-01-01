// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.Parcel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ParcelTest {
    private val item =
        ContextItemParcel(
            id = "n1",
            type = "note",
            title = "Groceries",
            content = "milk, eggs",
            timestamp = 42L,
            expiresAt = Protocol.NO_EXPIRY,
            sensitivity = Protocol.SENSITIVITY_PERSONAL,
            metadataKeys = arrayOf("folder"),
            metadataValues = arrayOf("inbox"),
        )

    private inline fun <T> roundTrip(write: (Parcel) -> Unit, read: (Parcel) -> T): T {
        val parcel = Parcel.obtain()
        try {
            write(parcel)
            parcel.setDataPosition(0)
            return read(parcel)
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun itemsSurviveARoundTrip() {
        val copy =
            roundTrip({ item.writeToParcel(it, 0) }, ContextItemParcel.CREATOR::createFromParcel)
        assertEquals("n1", copy.id)
        assertEquals("note", copy.type)
        assertEquals("Groceries", copy.title)
        assertEquals("milk, eggs", copy.content)
        assertEquals(42L, copy.timestamp)
        assertEquals(Protocol.NO_EXPIRY, copy.expiresAt)
        assertEquals(Protocol.SENSITIVITY_PERSONAL, copy.sensitivity)
        assertArrayEquals(arrayOf("folder"), copy.metadataKeys)
        assertArrayEquals(arrayOf("inbox"), copy.metadataValues)
    }

    @Test
    fun arraysOfItemsKeepTheirBoundaries() {
        val other =
            ContextItemParcel(
                "n2",
                "note",
                "Trip",
                "",
                7L,
                99L,
                Protocol.SENSITIVITY_PUBLIC,
                emptyArray(),
                emptyArray(),
            )
        val copies =
            roundTrip(
                { it.writeTypedArray(arrayOf(item, other), 0) },
                { it.createTypedArray(ContextItemParcel.CREATOR) },
            )
        assertEquals(listOf("n1", "n2"), copies?.map { it.id })
        assertEquals(99L, copies?.get(1)?.expiresAt)
    }

    @Test
    fun readersSkipFieldsAddedByNewerVersions() {
        val copies =
            roundTrip(
                { parcel ->
                    ParcelFrame.write(parcel) {
                        parcel.writeString("n9")
                        parcel.writeString("note")
                        parcel.writeString("Title")
                        parcel.writeString("Body")
                        parcel.writeLong(1L)
                        parcel.writeLong(Protocol.NO_EXPIRY)
                        parcel.writeInt(Protocol.SENSITIVITY_PUBLIC)
                        parcel.writeStringArray(emptyArray())
                        parcel.writeStringArray(emptyArray())
                        parcel.writeString("a field from protocol version 2")
                        parcel.writeLong(123L)
                    }
                    item.writeToParcel(parcel, 0)
                },
                {
                    listOf(
                        ContextItemParcel.CREATOR.createFromParcel(it),
                        ContextItemParcel.CREATOR.createFromParcel(it),
                    )
                },
            )
        assertEquals(listOf("n9", "n1"), copies.map { it.id })
    }

    @Test
    fun queriesSurviveARoundTrip() {
        val query = ContextQueryParcel(null, arrayOf("call"), ContextQueryParcel.NO_SINCE, 10)
        val copy =
            roundTrip({ query.writeToParcel(it, 0) }, ContextQueryParcel.CREATOR::createFromParcel)
        assertNull(copy.text)
        assertArrayEquals(arrayOf("call"), copy.types)
        assertEquals(ContextQueryParcel.NO_SINCE, copy.since)
        assertEquals(10, copy.limit)
    }

    @Test
    fun typesSurviveARoundTrip() {
        val type =
            ContextTypeParcel(
                "message",
                "Messages",
                arrayOf("texts", "sms"),
                arrayOf("unread"),
                arrayOf(arrayOf("unread", "new")),
            )
        val copy =
            roundTrip({ type.writeToParcel(it, 0) }, ContextTypeParcel.CREATOR::createFromParcel)
        assertEquals("message", copy.id)
        assertEquals("Messages", copy.label)
        assertArrayEquals(arrayOf("texts", "sms"), copy.synonyms)
        assertArrayEquals(arrayOf("unread"), copy.flagKeys)
        assertArrayEquals(arrayOf("unread", "new"), copy.flagSynonyms[0])
    }

    @Test
    fun actionsSurviveARoundTrip() {
        val action =
            ActionParcel(
                "list.add",
                "Add to shopping list",
                "Adds an item",
                arrayOf("item"),
                arrayOf(Protocol.SLOT_TEXT),
                arrayOf("add {item}", "buy {item}", "get {item}"),
            )
        val copies =
            roundTrip(
                { it.writeTypedArray(arrayOf(action, action), 0) },
                { it.createTypedArray(ActionParcel.CREATOR) },
            )
        val copy = copies?.get(1)
        assertEquals("list.add", copy?.id)
        assertEquals("Add to shopping list", copy?.name)
        assertEquals("Adds an item", copy?.description)
        assertArrayEquals(arrayOf("item"), copy?.slotNames)
        assertArrayEquals(arrayOf(Protocol.SLOT_TEXT), copy?.slotKinds)
        assertArrayEquals(arrayOf("add {item}", "buy {item}", "get {item}"), copy?.examples)
    }

    @Test
    fun actionsWithUnpairedSlotsKeepOnlyThePairs() {
        val copy =
            roundTrip(
                { parcel ->
                    ParcelFrame.write(parcel) {
                        parcel.writeString("a")
                        parcel.writeString("A")
                        parcel.writeString("")
                        parcel.writeStringArray(arrayOf("x", "y"))
                        parcel.writeStringArray(arrayOf(Protocol.SLOT_TEXT))
                        parcel.writeStringArray(emptyArray())
                    }
                },
                ActionParcel.CREATOR::createFromParcel,
            )
        assertArrayEquals(arrayOf("x"), copy.slotNames)
    }

    @Test
    fun signalsSurviveARoundTrip() {
        val signal =
            SignalParcel("message", "m1", 42L, Protocol.SENSITIVITY_SENSITIVE, "From Sam", true)
        val copy =
            roundTrip({ signal.writeToParcel(it, 0) }, SignalParcel.CREATOR::createFromParcel)
        assertEquals("message", copy.type)
        assertEquals("m1", copy.itemId)
        assertEquals(42L, copy.timestamp)
        assertEquals(Protocol.SENSITIVITY_SENSITIVE, copy.sensitivity)
        assertEquals("From Sam", copy.title)
        assertEquals(true, copy.notify)
    }

    @Test
    fun signalsSkipFieldsAddedByNewerVersions() {
        val plain = SignalParcel("item", "i2", 7L, Protocol.SENSITIVITY_PUBLIC, null, false)
        val copies =
            roundTrip(
                { parcel ->
                    ParcelFrame.write(parcel) {
                        parcel.writeString("item")
                        parcel.writeString("i1")
                        parcel.writeLong(1L)
                        parcel.writeInt(Protocol.SENSITIVITY_PERSONAL)
                        parcel.writeString(null)
                        parcel.writeInt(1)
                        parcel.writeString("a field from a later protocol")
                    }
                    plain.writeToParcel(parcel, 0)
                },
                {
                    listOf(
                        SignalParcel.CREATOR.createFromParcel(it),
                        SignalParcel.CREATOR.createFromParcel(it),
                    )
                },
            )
        assertEquals(listOf("i1", "i2"), copies.map { it.itemId })
        assertNull(copies[0].title)
        assertEquals(listOf(true, false), copies.map { it.notify })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFramesLongerThanTheData() {
        roundTrip({ it.writeInt(10_000) }, ContextItemParcel.CREATOR::createFromParcel)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAStringArrayLongerThanItsFrame() {
        roundTrip(
            { dest ->
                ParcelFrame.write(dest) {
                    dest.writeString("milk")
                    dest.writeInt(Int.MAX_VALUE)
                }
            },
            ContextQueryParcel.CREATOR::createFromParcel,
        )
    }

    @Test
    fun actionsKeepWhatProtocol5SaysOfThem() {
        val action =
            ActionParcel(
                "list.clear",
                "Clear",
                "",
                arrayOf("list"),
                arrayOf(Protocol.SLOT_TEXT),
                emptyArray(),
                Protocol.EFFECT_CONFIRM,
                arrayOf(ActionParcel.SlotDetails(false, "Which list?", arrayOf("Home", "Work"))),
            )
        val copy =
            roundTrip({ action.writeToParcel(it, 0) }, ActionParcel.CREATOR::createFromParcel)
        assertEquals(Protocol.EFFECT_CONFIRM, copy.effect)
        assertEquals(false, copy.slotDetails[0].required)
        assertEquals("Which list?", copy.slotDetails[0].question)
        assertArrayEquals(arrayOf("Home", "Work"), copy.slotDetails[0].choices)
    }

    @Test
    fun whatOlderAppsWriteReadsAsBefore() {
        val action =
            roundTrip(
                { parcel ->
                    ParcelFrame.write(parcel) {
                        parcel.writeString("a")
                        parcel.writeString("A")
                        parcel.writeString("")
                        parcel.writeStringArray(arrayOf("x"))
                        parcel.writeStringArray(arrayOf(Protocol.SLOT_TEXT))
                        parcel.writeStringArray(emptyArray())
                    }
                    parcel.writeInt(7)
                },
                ActionParcel.CREATOR::createFromParcel,
            )
        assertEquals(Protocol.EFFECT_CHANGES, action.effect)
        assertEquals(true, action.slotDetails.single().required)
        val signal =
            roundTrip(
                { parcel ->
                    ParcelFrame.write(parcel) {
                        parcel.writeString("t")
                        parcel.writeString("i")
                        parcel.writeLong(1L)
                        parcel.writeInt(0)
                        parcel.writeString(null)
                        parcel.writeInt(0)
                    }
                    parcel.writeString("next")
                },
                SignalParcel.CREATOR::createFromParcel,
            )
        assertNull(signal.link)
    }

    @Test
    fun requestsAndRepliesSurviveARoundTrip() {
        val request =
            ActionRequestParcel(
                "r1",
                "a",
                arrayOf("n"),
                arrayOf("two"),
                arrayOf("2"),
                confirmed = true,
                undo = "u",
            )
        val asked =
            roundTrip(
                { request.writeToParcel(it, 0) },
                ActionRequestParcel.CREATOR::createFromParcel,
            )
        assertEquals(listOf("r1", "a", "u"), listOf(asked.id, asked.actionId, asked.undo))
        assertArrayEquals(arrayOf("2"), asked.slotValues)
        assertEquals(true, asked.confirmed)
        val option = ActionReplyParcel.Option("Sam", arrayOf("id"), arrayOf("7"))
        val reply =
            ActionReplyParcel(Protocol.ACTION_CHOOSE, "Which?", "app:1", "u", arrayOf(option))
        val copy =
            roundTrip({ reply.writeToParcel(it, 0) }, ActionReplyParcel.CREATOR::createFromParcel)
        assertEquals(Protocol.ACTION_CHOOSE, copy.status)
        assertEquals(listOf("Which?", "app:1", "u"), listOf(copy.text, copy.link, copy.undo))
        assertEquals("Sam", copy.options.single().label)
        assertArrayEquals(arrayOf("7"), copy.options.single().slotTexts)
    }
}
