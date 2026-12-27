// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.DeadObjectException
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.assistant.sdk.protocol.ISignalSink
import org.prauga.assistant.sdk.protocol.Protocol
import org.prauga.assistant.sdk.protocol.SignalParcel
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SignalsTest {
    private val signal = AssistantSignal("shopping_item", "i1", title = "Added milk")

    private class RecordingSink(private val dead: Boolean = false) : ISignalSink.Stub() {
        val received = mutableListOf<SignalParcel>()

        override fun signal(signal: SignalParcel?) {
            if (dead) throw DeadObjectException()
            signal?.let { received += it }
        }
    }

    private fun sender(
        sink: ISignalSink?,
        trusted: Set<String>,
        broadcasts: MutableList<String>,
        dropped: MutableList<ISignalSink> = mutableListOf(),
    ) =
        SignalSender(
            sink = { sink },
            dropSink = { dropped += it },
            assistants = { AssistantConfig.DEFAULT_PACKAGES },
            trusted = { it in trusted },
            broadcast = { assistant, _ -> broadcasts += assistant },
        )

    @Test
    fun anOpenSinkGetsTheSignalOneWay() {
        val sink = RecordingSink()
        val broadcasts = mutableListOf<String>()
        assertTrue(sender(sink, emptySet(), broadcasts).send(signal.toParcel()))
        assertEquals(listOf("i1"), sink.received.map { it.itemId })
        assertTrue(broadcasts.isEmpty())
    }

    @Test
    fun aDeadSinkFallsBackToABroadcastToTrustedAssistantsOnly() {
        val sink = RecordingSink(dead = true)
        val broadcasts = mutableListOf<String>()
        val dropped = mutableListOf<ISignalSink>()
        val sent =
            sender(sink, setOf("org.prauga.assistant"), broadcasts, dropped).send(signal.toParcel())
        assertTrue(sent)
        assertEquals(listOf("org.prauga.assistant"), broadcasts)
        assertEquals(listOf<ISignalSink>(sink), dropped)
    }

    @Test
    fun nothingIsSentWithoutATrustedAssistant() {
        val broadcasts = mutableListOf<String>()
        assertFalse(sender(null, emptySet(), broadcasts).send(signal.toParcel()))
        assertTrue(broadcasts.isEmpty())
    }

    @Test
    fun theBroadcastCarriesEveryFieldAndProvesItsSender() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val parcel =
            AssistantSignal(
                    "message",
                    "m1",
                    title = "New message\nfrom Sam",
                    timestamp = 5L,
                    sensitivity = Sensitivity.SENSITIVE,
                    notify = true,
                )
                .toParcel()
        val intent =
            SignalBroadcast.intent("org.prauga.assistant", parcel, SignalBroadcast.sender(app))
        assertEquals(Protocol.ACTION_SIGNAL, intent.action)
        assertEquals("org.prauga.assistant", intent.`package`)
        assertEquals(Protocol.VERSION, intent.getIntExtra(Protocol.EXTRA_VERSION, 0))
        assertEquals("message", intent.getStringExtra(Protocol.EXTRA_SIGNAL_TYPE))
        assertEquals("m1", intent.getStringExtra(Protocol.EXTRA_SIGNAL_ITEM_ID))
        assertEquals(5L, intent.getLongExtra(Protocol.EXTRA_SIGNAL_TIMESTAMP, 0L))
        assertEquals(
            Protocol.SENSITIVITY_SENSITIVE,
            intent.getIntExtra(Protocol.EXTRA_SIGNAL_SENSITIVITY, -1),
        )
        assertEquals("New message from Sam", intent.getStringExtra(Protocol.EXTRA_SIGNAL_TITLE))
        assertTrue(intent.getBooleanExtra(Protocol.EXTRA_SIGNAL_NOTIFY, false))
        val token = sender(intent)
        assertEquals(app.packageName, token?.creatorPackage)
    }

    @Test
    fun titlesAreCutToOneShortLine() {
        val long = AssistantSignal("t", "i", title = "x".repeat(500)).toParcel()
        assertEquals(Protocol.MAX_SIGNAL_TITLE_CHARS, long.title?.length)
        assertNull(AssistantSignal("t", "i", title = " \n ").toParcel().title)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aSignalNeedsAType() {
        AssistantSignal(" ", "i1")
    }

    @Test(expected = IllegalArgumentException::class)
    fun aSignalNeedsAnItemId() {
        AssistantSignal("t", "")
    }

    @Test
    fun withoutVeyaInstalledNothingLeavesTheApp() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        AssistantSDK.configure(AssistantConfig())
        assertFalse(AssistantSDK.signal(app, signal))
    }

    private fun sender(intent: Intent): PendingIntent? =
        intent.getParcelableExtra(Protocol.EXTRA_SENDER, PendingIntent::class.java)
}
