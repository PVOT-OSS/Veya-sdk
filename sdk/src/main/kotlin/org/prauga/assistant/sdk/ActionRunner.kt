// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.util.Log
import org.prauga.assistant.sdk.protocol.ActionReplyParcel
import org.prauga.assistant.sdk.protocol.ActionRequestParcel
import org.prauga.assistant.sdk.protocol.Protocol

/**
 * Runs what the assistant asked for and answers every request exactly once, whatever the app's code
 * does: the call is one-way, so without an answer the assistant would wait.
 */
internal class ActionRunner(private val kept: Int = KEPT) {
    private class Run {
        var reply: ActionReplyParcel? = null
        val waiting = ArrayList<(ActionReplyParcel) -> Unit>(1)
    }

    /** The latest requests by id, so one sent again is answered and not run again. */
    private val runs =
        object : LinkedHashMap<String, Run>() {
            override fun removeEldestEntry(eldest: Map.Entry<String, Run>): Boolean = size > kept
        }

    fun run(
        provider: ActionProvider,
        request: ActionRequestParcel,
        answer: (ActionReplyParcel) -> Unit,
    ) {
        val run = Run()
        run.waiting += answer
        val key = request.id
        var known: Run? = null
        val before =
            synchronized(runs) {
                known = if (key.isEmpty()) null else runs[key]
                if (known == null && key.isNotEmpty()) runs[key] = run
                known?.let { if (it.reply == null) it.waiting += answer }
                known?.reply
            }
        before?.let(answer)
        if (known != null) return
        start({ reply(provider, request) }) { outcome ->
            val reply =
                outcome.getOrElse {
                    Log.w(TAG, "Action ${request.actionId} failed", it)
                    ActionReplyParcel(Protocol.ACTION_FAILED)
                }
            val waiting =
                synchronized(runs) {
                    run.reply = reply
                    run.waiting.toList()
                }
            waiting.forEach { it(reply) }
        }
    }

    private suspend fun reply(
        provider: ActionProvider,
        request: ActionRequestParcel,
    ): ActionReplyParcel {
        request.undo?.let {
            return provider.undo(it).toParcel()
        }
        val action =
            provider.actions.firstOrNull { it.id == request.actionId }
                ?: return ActionReplyParcel(Protocol.ACTION_UNKNOWN)
        if (action.effect == ActionEffect.CONFIRM && !request.confirmed) return REFUSED
        return provider.perform(request.toRequest()).toParcel()
    }

    companion object {
        val REFUSED = ActionReplyParcel(Protocol.ACTION_REFUSED)
        private const val KEPT = 32
    }
}

internal const val TAG = "VeyaSDK"

/** Arrays read off a parcel can hold nulls and differ in length whatever their type says. */
private fun ActionRequestParcel.toRequest(): ActionRequest {
    fun paired(values: Array<out String?>): Map<String, String> = buildMap {
        slotNames.asList<String?>().take(Protocol.MAX_SLOTS * 2).forEachIndexed { i, name ->
            val value = values.getOrNull(i)
            if (name != null && !value.isNullOrEmpty())
                put(name, value.take(Protocol.MAX_SLOT_VALUE_CHARS))
        }
    }
    return ActionRequest(id, actionId, paired(slotTexts), paired(slotValues))
}

private fun ActionResult.toParcel(): ActionReplyParcel =
    ActionReplyParcel(
        status =
            when {
                options.isNotEmpty() -> Protocol.ACTION_CHOOSE
                succeeded -> Protocol.ACTION_DONE
                else -> Protocol.ACTION_FAILED
            },
        text = text.trim().take(Protocol.MAX_RESULT_CHARS),
        link = link,
        undo = undo,
        options =
            Array(options.size) { i ->
                val slots = options[i].slots.entries.toList()
                ActionReplyParcel.Option(
                    options[i].label,
                    Array(slots.size) { slots[it].key },
                    Array(slots.size) { slots[it].value.take(Protocol.MAX_SLOT_VALUE_CHARS) },
                )
            },
    )
