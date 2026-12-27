// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import org.prauga.assistant.sdk.protocol.ActionParcel
import org.prauga.assistant.sdk.protocol.ActionReplyParcel
import org.prauga.assistant.sdk.protocol.ActionRequestParcel
import org.prauga.assistant.sdk.protocol.ContextItemParcel
import org.prauga.assistant.sdk.protocol.ContextQueryParcel
import org.prauga.assistant.sdk.protocol.ContextTypeParcel
import org.prauga.assistant.sdk.protocol.IActionCallback
import org.prauga.assistant.sdk.protocol.IActionReplyCallback
import org.prauga.assistant.sdk.protocol.IContextProvider
import org.prauga.assistant.sdk.protocol.ISignalSink
import org.prauga.assistant.sdk.protocol.Protocol

/** What the assistant binds. Every answer but the version is only for an assistant you trust. */
internal class ContextProviderService : Service() {
    private val binder =
        object : IContextProvider.Stub() {
            override fun protocolVersion(): Int = Protocol.VERSION

            override fun requestSync() {
                trustedCaller()
            }

            override fun query(query: ContextQueryParcel?): Array<ContextItemParcel> {
                val provider = verifiedProvider() ?: return NO_ITEMS
                val request = query?.toQuery() ?: return NO_ITEMS
                val answer = await(QUERY_MILLIS) { items(provider, request) }
                answer?.exceptionOrNull()?.let { Log.w(TAG, "The query failed", it) }
                return answer?.getOrNull() ?: NO_ITEMS
            }

            override fun types(): Array<String> =
                orElse(emptyArray()) {
                    vocabulary().map { it.id }.toTypedArray()
                }

            override fun describe(): Array<ContextTypeParcel> =
                orElse(emptyArray()) { vocabulary().map { it.toParcel() }.toTypedArray() }

            override fun maxSensitivity(): Int =
                verifiedProvider()?.maxSensitivity?.toCode() ?: Protocol.SENSITIVITY_PUBLIC

            override fun actions(): Array<ActionParcel> = offers(Protocol.VERSION_ACTIONS)

            override fun offers(callerVersion: Int): Array<ActionParcel> =
                orElse(NO_ACTIONS) {
                    actionProvider()
                        ?.actions
                        .orEmpty()
                        .filter {
                            callerVersion >= Protocol.VERSION_REQUESTS ||
                                it.effect != ActionEffect.CONFIRM
                        }
                        .take(Protocol.MAX_ACTIONS)
                        .map { it.toParcel() }
                        .toTypedArray()
                }

            override fun perform(
                actionId: String?,
                slotNames: Array<String>?,
                slotValues: Array<String>?,
                callback: IActionCallback?,
            ) {
                if (callback == null) return
                val names = slotNames ?: emptyArray()
                val request =
                    ActionRequestParcel(
                        id = "",
                        actionId = actionId.orEmpty(),
                        slotNames = names,
                        slotTexts = slotValues ?: emptyArray(),
                        slotValues = emptyArray(),
                    )
                run(request) { reply ->
                    // Callers before protocol 5 know no question, only that nothing was done.
                    val status =
                        if (reply.status == Protocol.ACTION_CHOOSE) Protocol.ACTION_FAILED
                        else reply.status
                    callback.onResult(status, reply.text)
                }
            }

            override fun request(request: ActionRequestParcel?, callback: IActionReplyCallback?) {
                if (request == null || callback == null) return
                run(request, callback::onReply)
            }

            override fun attachSignalSink(sink: ISignalSink?) {
                if (sink != null && trustedCaller()) AssistantSDK.attachSignalSink(sink)
            }

            override fun trustsCaller(): Boolean = trustedCaller()
        }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun run(request: ActionRequestParcel, answer: (ActionReplyParcel) -> Unit) {
        val reply: (ActionReplyParcel) -> Unit = {
            try {
                answer(it)
            } catch (e: RemoteException) {
                Log.w(TAG, "The assistant left before its answer", e)
            }
        }
        val provider = actionProvider()
        if (provider == null) reply(ActionRunner.REFUSED)
        else AssistantSDK.runner.run(provider, request, reply)
    }

    private suspend fun items(
        provider: ContextProvider,
        request: ContextQuery,
    ): Array<ContextItemParcel> {
        val ceiling = provider.maxSensitivity
        var room = Protocol.MAX_ANSWER_CHARS
        return provider
            .query(request)
            .asSequence()
            .filter { it.sensitivity <= ceiling }
            .take(request.limit)
            .map { it.toParcel() }
            .takeWhile {
                room -= it.chars()
                room >= 0
            }
            .toList()
            .toTypedArray()
    }

    private fun ContextItemParcel.chars(): Int =
        id.length +
            type.length +
            title.length +
            content.length +
            (link?.length ?: 0) +
            metadataKeys.sumOf { it.length } +
            metadataValues.sumOf { it.length }

    private fun vocabulary(): List<ContextType> =
        verifiedProvider()?.types.orEmpty().take(Protocol.MAX_TYPES)

    /** A list the app fails to make is an empty one to the assistant, not a crash over binder. */
    private inline fun <T> orElse(nothing: T, make: () -> T): T =
        try {
            make()
        } catch (e: Exception) {
            Log.w(TAG, "The app could not describe itself", e)
            nothing
        }

    private fun verifiedProvider(): ContextProvider? =
        if (trustedCaller()) AssistantSDK.provider() else null

    private fun actionProvider(): ActionProvider? =
        if (trustedCaller()) AssistantSDK.actionProvider() else null

    private fun trustedCaller(): Boolean =
        AssistantSDK.verifier(applicationContext).isTrusted(Binder.getCallingUid())

    private companion object {
        /** The assistant has long moved on by then; this only frees the binder thread. */
        const val QUERY_MILLIS = 2_000L
        val NO_ITEMS = emptyArray<ContextItemParcel>()
        val NO_ACTIONS = emptyArray<ActionParcel>()
    }
}
