// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.testing

import org.prauga.assistant.sdk.ActionEffect
import org.prauga.assistant.sdk.ActionOption
import org.prauga.assistant.sdk.ActionProvider
import org.prauga.assistant.sdk.ActionRequest
import org.prauga.assistant.sdk.ActionResult
import org.prauga.assistant.sdk.ActionSlot
import org.prauga.assistant.sdk.AssistantAction
import org.prauga.assistant.sdk.ContextItem
import org.prauga.assistant.sdk.ContextProvider
import org.prauga.assistant.sdk.ContextQuery

/**
 * Stands in for Veya in a test: asks your providers what Veya would and keeps its rules, with no
 * phone and no Veya. It reads requests more simply than Veya does, by your examples only, so a
 * request it understands is one Veya understands too, unless Veya has a feature of its own for it.
 *
 * ```
 * val veya = FakeVeya(actions = ShoppingList())
 * val said = veya.say("add oat milk to my shopping list") as Said.Ran
 * assertEquals("Added oat milk.", said.result.text)
 * ```
 */
public class FakeVeya(
    private val context: ContextProvider? = null,
    private val actions: ActionProvider? = null,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var requests = 0

    /** What Veya would have to show for a request: your items after its checks. */
    public suspend fun ask(
        text: String? = null,
        types: Set<String> = emptySet(),
        since: Long? = null,
        limit: Int = 5,
    ): List<ContextItem> {
        val provider = context ?: return emptyList()
        return provider
            .query(ContextQuery(text, types, since, limit))
            .filter { it.sensitivity <= provider.maxSensitivity }
            .filter { types.isEmpty() || it.type in types }
            .filter { item -> since == null || item.timestamp >= since }
            .filter { item -> item.expiresAt?.let { it > now() } != false }
            .take(limit)
    }

    /** Says [request] to Veya; [confirm] is the user's answer when an action asks first. */
    public suspend fun say(request: String, confirm: Boolean = true): Said {
        val (action, texts) = understand(request) ?: return Said.NotUnderstood
        action.slots
            .firstOrNull { it.required && texts[it.name].isNullOrBlank() }
            ?.let {
                return Said.Missing(action, it)
            }
        if (action.effect == ActionEffect.CONFIRM && !confirm) return Said.Declined(action)
        return run(action, texts)
    }

    /** Picks [option] after a result that asked which one was meant. */
    public suspend fun pick(ran: Said.Ran, option: ActionOption): Said.Ran =
        run(ran.action, ran.request.texts + option.slots)

    /** Taps Undo; null when the result offered none. */
    public suspend fun undo(ran: Said.Ran): ActionResult? =
        ran.result.undo?.let { requireNotNull(actions).undo(it) }

    private suspend fun run(action: AssistantAction, texts: Map<String, String>): Said.Ran {
        val request = ActionRequest("fake-${++requests}", action.id, texts)
        return Said.Ran(action, request, requireNotNull(actions).perform(request))
    }

    private fun understand(request: String): Pair<AssistantAction, Map<String, String>>? {
        val said = request.trim().trimEnd('.', '!', '?').replace(SPACES, " ")
        return actions
            ?.actions
            .orEmpty()
            .flatMap { action -> action.examples.map { action to it } }
            .sortedByDescending { (_, example) -> SLOT.replace(example, "").length }
            .firstNotNullOfOrNull { (action, example) ->
                read(example, said)?.let { action to it }
            }
    }

    private fun read(example: String, said: String): Map<String, String>? {
        val names = SLOT.findAll(example).map { it.groupValues[1] }.toList()
        val words = SLOT.split(example.trim().replace(SPACES, " ")).map(Regex::escape)
        val pattern = Regex(words.joinToString("(.+?)"), RegexOption.IGNORE_CASE)
        val found = pattern.matchEntire(said) ?: return null
        return names.zip(found.groupValues.drop(1)).toMap()
    }

    private companion object {
        val SLOT = Regex("\\{([a-z][a-z0-9]*)\\}")
        val SPACES = Regex("\\s+")
    }
}

/** What came of [FakeVeya.say]. */
public sealed interface Said {
    /** No example is worded like the request. */
    public object NotUnderstood : Said

    /** Veya would ask for [slot] first. */
    public class Missing(public val action: AssistantAction, public val slot: ActionSlot) : Said

    /** The user said no to an action that asks first; your app was not called. */
    public class Declined(public val action: AssistantAction) : Said

    /** Your app ran it. */
    public class Ran(
        public val action: AssistantAction,
        public val request: ActionRequest,
        public val result: ActionResult,
    ) : Said
}
