// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import java.io.FileDescriptor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins the wire contract between apps and Veya. Apps built against older SDKs stay installed for
 * years, so these values only ever grow: a failure here means a change would break apps in the
 * field. Add new methods with new transaction codes and raise [Protocol.VERSION] instead; see
 * docs/protocol.md.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProtocolCompatTest {
    @Test
    fun versionsArePinned() {
        assertEquals(5, Protocol.VERSION)
        assertEquals(2, Protocol.VERSION_DESCRIBE)
        assertEquals(3, Protocol.VERSION_ACTIONS)
        assertEquals(4, Protocol.VERSION_SIGNALS)
        assertEquals(5, Protocol.VERSION_REQUESTS)
    }

    @Test
    fun discoveryNamesArePinned() {
        assertEquals("org.prauga.assistant.sdk.action.REGISTRY", Protocol.ACTION_REGISTRY)
        assertEquals("org.prauga.assistant.sdk.action.PROVIDER", Protocol.ACTION_PROVIDER)
        assertEquals(
            "org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER",
            Protocol.PERMISSION_BIND_PROVIDER,
        )
    }

    @Test
    fun signalNamesArePinned() {
        assertEquals("org.prauga.assistant.sdk.action.SIGNAL", Protocol.ACTION_SIGNAL)
        assertEquals("org.prauga.assistant.sdk.action.SIGNAL_SENDER", Protocol.ACTION_SIGNAL_SENDER)
        val extra = "org.prauga.assistant.sdk.extra."
        assertEquals(
            listOf(
                "VERSION",
                "SENDER",
                "SIGNAL_TYPE",
                "SIGNAL_ITEM_ID",
                "SIGNAL_TIMESTAMP",
                "SIGNAL_SENSITIVITY",
                "SIGNAL_TITLE",
                "SIGNAL_NOTIFY",
                "SIGNAL_LINK",
            ),
            listOf(
                    Protocol.EXTRA_VERSION,
                    Protocol.EXTRA_SENDER,
                    Protocol.EXTRA_SIGNAL_TYPE,
                    Protocol.EXTRA_SIGNAL_ITEM_ID,
                    Protocol.EXTRA_SIGNAL_TIMESTAMP,
                    Protocol.EXTRA_SIGNAL_SENSITIVITY,
                    Protocol.EXTRA_SIGNAL_TITLE,
                    Protocol.EXTRA_SIGNAL_NOTIFY,
                    Protocol.EXTRA_SIGNAL_LINK,
                )
                .map { it.removePrefix(extra) },
        )
        assertEquals(120, Protocol.MAX_SIGNAL_TITLE_CHARS)
        assertEquals(10, Protocol.SIGNAL_BURST)
        assertEquals(6_000L, Protocol.SIGNAL_REFILL_MILLIS)
    }

    @Test
    fun codesArePinned() {
        assertEquals(
            listOf(0, 1, 2),
            listOf(
                Protocol.SENSITIVITY_PUBLIC,
                Protocol.SENSITIVITY_PERSONAL,
                Protocol.SENSITIVITY_SENSITIVE,
            ),
        )
        assertEquals(
            listOf(-1, -2, -3, -4, -5, -6),
            listOf(
                Protocol.RESULT_NOT_ENABLED,
                Protocol.RESULT_CALLER_MISMATCH,
                Protocol.RESULT_TOO_MANY_ITEMS,
                Protocol.RESULT_QUOTA_EXCEEDED,
                Protocol.RESULT_INVALID_ITEM,
                Protocol.RESULT_RATE_LIMITED,
            ),
        )
        assertEquals(
            listOf(0, 1, 2, 3, 4),
            listOf(
                Protocol.ACTION_DONE,
                Protocol.ACTION_FAILED,
                Protocol.ACTION_UNKNOWN,
                Protocol.ACTION_REFUSED,
                Protocol.ACTION_CHOOSE,
            ),
        )
        assertEquals(
            listOf(0, 1, 2),
            listOf(Protocol.EFFECT_READS, Protocol.EFFECT_CHANGES, Protocol.EFFECT_CONFIRM),
        )
        assertEquals(
            listOf("text", "number", "duration", "time", "date", "person", "place"),
            listOf(
                Protocol.SLOT_TEXT,
                Protocol.SLOT_NUMBER,
                Protocol.SLOT_DURATION,
                Protocol.SLOT_TIME,
                Protocol.SLOT_DATE,
                Protocol.SLOT_PERSON,
                Protocol.SLOT_PLACE,
            ),
        )
        assertEquals(Long.MIN_VALUE, ContextQueryParcel.NO_SINCE)
        assertEquals(-1L, Protocol.NO_EXPIRY)
    }

    @Test
    fun contextProviderMethodsArePinned() {
        assertEquals(
            listOf(
                "int protocolVersion()",
                "void requestSync()",
                "ContextItemParcel[] query(ContextQueryParcel)",
                "String[] types()",
                "int maxSensitivity()",
                "ContextTypeParcel[] describe()",
                "ActionParcel[] actions()",
                "void perform(String, String[], String[], IActionCallback)",
                "void attachSignalSink(ISignalSink)",
                "ActionParcel[] offers(int)",
                "void request(ActionRequestParcel, IActionReplyCallback)",
                "boolean trustsCaller()",
            ),
            signatures(IContextProvider::class.java),
        )
    }

    @Test
    fun contextProviderWireIsPinned() {
        val binder = RecordingBinder()
        val remote = IContextProvider.Stub.asInterface(binder)
        remote.protocolVersion()
        remote.requestSync()
        remote.query(ContextQueryParcel(null, emptyArray(), ContextQueryParcel.NO_SINCE, 1))
        remote.types()
        remote.maxSensitivity()
        remote.describe()
        remote.actions()
        remote.perform("a", emptyArray(), emptyArray(), null)
        remote.attachSignalSink(null)
        remote.offers(5)
        remote.request(null, null)
        remote.trustsCaller()
        assertEquals("org.prauga.assistant.sdk.protocol.IContextProvider", binder.descriptor)
        assertEquals(
            listOf(
                Call(0, oneway = false),
                Call(1, oneway = true),
                Call(2, oneway = false),
                Call(3, oneway = false),
                Call(4, oneway = false),
                Call(5, oneway = false),
                Call(6, oneway = false),
                Call(7, oneway = true),
                Call(8, oneway = true),
                Call(9, oneway = false),
                Call(10, oneway = true),
                Call(11, oneway = false),
            ),
            binder.calls,
        )
    }

    /**
     * A version 3 app keeps every transaction it knew; a newer provider answers them as before and
     * reports its version, so Veya knows it may attach a signal sink.
     */
    @Test
    fun aNewerProviderAnswersAVersion3Caller() {
        val provider = object : IContextProviderAdapter() {}
        val remote = IContextProvider.Stub.asInterface(LocalTransport(provider))
        assertEquals(5, remote.protocolVersion())
        assertEquals(0, remote.types().size)
        assertEquals(0, remote.actions().size)
    }

    /**
     * Veya never calls a method newer than the version an app reports, but an app built against
     * this SDK must still shrug off a transaction from a later protocol instead of crashing.
     */
    @Test
    fun aProviderIgnoresTransactionsFromALaterProtocol() {
        val provider = object : IContextProviderAdapter() {}
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken("org.prauga.assistant.sdk.protocol.IContextProvider")
            val handled =
                provider.transact(
                    IBinder.FIRST_CALL_TRANSACTION + 12,
                    data,
                    null,
                    IBinder.FLAG_ONEWAY,
                )
            assertEquals(false, handled)
        } finally {
            data.recycle()
        }
    }

    @Test
    fun signalSinkIsPinned() {
        assertEquals(listOf("void signal(SignalParcel)"), signatures(ISignalSink::class.java))
        val binder = RecordingBinder()
        ISignalSink.Stub.asInterface(binder)
            .signal(SignalParcel("t", "i", 0L, Protocol.SENSITIVITY_PUBLIC, null, false))
        assertEquals("org.prauga.assistant.sdk.protocol.ISignalSink", binder.descriptor)
        assertEquals(listOf(Call(0, oneway = true)), binder.calls)
    }

    @Test
    fun registryMethodsArePinned() {
        assertEquals(
            listOf(
                "int protocolVersion()",
                "void donate(String, ContextItemParcel[], IResultCallback)",
                "void remove(String, String[], IResultCallback)",
                "void removeAll(String, IResultCallback)",
                "void notifyChanged(String)",
            ),
            signatures(IAssistantRegistry::class.java),
        )
    }

    @Test
    fun registryWireIsPinned() {
        val binder = RecordingBinder()
        val remote = IAssistantRegistry.Stub.asInterface(binder)
        remote.protocolVersion()
        remote.donate("p", emptyArray(), null)
        remote.remove("p", emptyArray(), null)
        remote.removeAll("p", null)
        remote.notifyChanged("p")
        assertEquals("org.prauga.assistant.sdk.protocol.IAssistantRegistry", binder.descriptor)
        assertEquals(
            listOf(
                Call(0, oneway = false),
                Call(1, oneway = true),
                Call(2, oneway = true),
                Call(3, oneway = true),
                Call(4, oneway = true),
            ),
            binder.calls,
        )
    }

    @Test
    fun callbacksArePinned() {
        assertEquals(listOf("void onResult(int, String)"), signatures(IActionCallback::class.java))
        assertEquals(listOf("void onResult(int)"), signatures(IResultCallback::class.java))

        val action = RecordingBinder()
        IActionCallback.Stub.asInterface(action).onResult(Protocol.ACTION_DONE, "")
        assertEquals("org.prauga.assistant.sdk.protocol.IActionCallback", action.descriptor)
        assertEquals(listOf(Call(0, oneway = true)), action.calls)

        assertEquals(
            listOf("void onReply(ActionReplyParcel)"),
            signatures(IActionReplyCallback::class.java),
        )
        val reply = RecordingBinder()
        IActionReplyCallback.Stub.asInterface(reply).onReply(null)
        assertEquals("org.prauga.assistant.sdk.protocol.IActionReplyCallback", reply.descriptor)
        assertEquals(listOf(Call(0, oneway = true)), reply.calls)

        val result = RecordingBinder()
        IResultCallback.Stub.asInterface(result).onResult(0)
        assertEquals("org.prauga.assistant.sdk.protocol.IResultCallback", result.descriptor)
        assertEquals(listOf(Call(0, oneway = true)), result.calls)
    }

    /** A provider that answers like an app with nothing to share. */
    private abstract class IContextProviderAdapter : IContextProvider.Stub() {
        override fun protocolVersion(): Int = Protocol.VERSION

        override fun requestSync() = Unit

        override fun query(query: ContextQueryParcel?): Array<ContextItemParcel> = emptyArray()

        override fun types(): Array<String> = emptyArray()

        override fun maxSensitivity(): Int = Protocol.SENSITIVITY_PUBLIC

        override fun describe(): Array<ContextTypeParcel> = emptyArray()

        override fun actions(): Array<ActionParcel> = emptyArray()

        override fun perform(
            actionId: String?,
            slotNames: Array<String>?,
            slotValues: Array<String>?,
            callback: IActionCallback?,
        ) = Unit

        override fun attachSignalSink(sink: ISignalSink?) = Unit

        override fun offers(callerVersion: Int): Array<ActionParcel> = emptyArray()

        override fun request(request: ActionRequestParcel?, callback: IActionReplyCallback?) = Unit

        override fun trustsCaller(): Boolean = false
    }

    /** Carries proxy calls into [target] through real parcels, as a remote binder would. */
    private class LocalTransport(private val target: IBinder) : IBinder by target {
        override fun queryLocalInterface(descriptor: String): IInterface? = null

        override fun transact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            data.setDataPosition(0)
            val handled = target.transact(code, data, reply, flags)
            reply?.setDataPosition(0)
            return handled
        }
    }

    /** One transaction: [index] counts from [IBinder.FIRST_CALL_TRANSACTION]. */
    private data class Call(val index: Int, val oneway: Boolean)

    /** Stands in for the remote side and records what each proxy call sent. */
    private class RecordingBinder : IBinder {
        val calls = mutableListOf<Call>()
        var descriptor: String? = null

        override fun transact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            calls += Call(code - IBinder.FIRST_CALL_TRANSACTION, flags and IBinder.FLAG_ONEWAY != 0)
            return true
        }

        override fun getInterfaceDescriptor(): String? = descriptor

        override fun pingBinder(): Boolean = true

        override fun isBinderAlive(): Boolean = true

        override fun queryLocalInterface(descriptor: String): IInterface? {
            this.descriptor = descriptor
            return null
        }

        override fun dump(fd: FileDescriptor, args: Array<out String>?) = Unit

        override fun dumpAsync(fd: FileDescriptor, args: Array<out String>?) = Unit

        override fun linkToDeath(recipient: IBinder.DeathRecipient, flags: Int) = Unit

        override fun unlinkToDeath(recipient: IBinder.DeathRecipient, flags: Int): Boolean = true
    }

    private fun signatures(type: Class<*>): List<String> =
        type.declaredMethods
            .filter { it.declaringClass == type }
            .sortedBy { transactionIndex(type, it.name) }
            .map { method ->
                val params = method.parameterTypes.joinToString(", ") { it.simpleName }
                "${method.returnType.simpleName} ${method.name}($params)"
            }

    private fun transactionIndex(type: Class<*>, method: String): Int {
        val stub = type.declaredClasses.first { it.simpleName == "Stub" }
        val field = stub.getDeclaredField("TRANSACTION_$method")
        field.isAccessible = true
        return field.getInt(null) - IBinder.FIRST_CALL_TRANSACTION
    }
}
