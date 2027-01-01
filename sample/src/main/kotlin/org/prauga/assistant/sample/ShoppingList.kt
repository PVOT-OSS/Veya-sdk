// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import org.prauga.assistant.sdk.ActionEffect
import org.prauga.assistant.sdk.ActionOption
import org.prauga.assistant.sdk.ActionProvider
import org.prauga.assistant.sdk.ActionRequest
import org.prauga.assistant.sdk.ActionResult
import org.prauga.assistant.sdk.ActionSlot
import org.prauga.assistant.sdk.AssistantAction
import org.prauga.assistant.sdk.ContextFlag
import org.prauga.assistant.sdk.ContextItem
import org.prauga.assistant.sdk.ContextProvider
import org.prauga.assistant.sdk.ContextQuery
import org.prauga.assistant.sdk.ContextType
import org.prauga.assistant.sdk.Sensitivity

/**
 * A shopping list kept in memory. It tells Veya the words people use for it ("shopping list",
 * "groceries") and for bought items, answers "what's on my shopping list", and offers actions:
 * adding an item, which can be undone, marking one bought, and clearing the list, which asks first.
 * [onAdded] hears of each item added, with its id and name.
 */
class ShoppingList(
    private val onChange: () -> Unit,
    private val onAdded: (id: String, name: String) -> Unit = { _, _ -> },
) : ContextProvider, ActionProvider {
    private class Entry(val id: String, val name: String, val added: Long, val bought: Boolean)

    private val entries = CopyOnWriteArrayList<Entry>()

    override val types: List<ContextType> =
        listOf(
            ContextType(
                id = TYPE,
                label = "Shopping list",
                synonyms = listOf("shopping list", "groceries", "things to buy"),
                flags = listOf(ContextFlag(BOUGHT, listOf("bought", "picked up"))),
            ),
        )

    override val maxSensitivity: Sensitivity = Sensitivity.PERSONAL

    override suspend fun query(query: ContextQuery): List<ContextItem> {
        if (query.types.isNotEmpty() && TYPE !in query.types) return emptyList()
        val since = query.since ?: Long.MIN_VALUE
        val text = query.text
        return entries
            .asSequence()
            .filter { it.added >= since }
            .filter { text == null || it.name.contains(text, ignoreCase = true) }
            .sortedByDescending { it.added }
            .take(query.limit)
            .map {
                ContextItem(
                    id = it.id,
                    type = TYPE,
                    title = it.name,
                    timestamp = it.added,
                    sensitivity = Sensitivity.PERSONAL,
                    metadata = mapOf(BOUGHT to it.bought.toString()),
                    link = link(it.id),
                )
            }
            .toList()
    }

    override val actions: List<AssistantAction> =
        listOf(
            AssistantAction(
                id = ADD_ITEM,
                name = "Add to shopping list",
                description = "Adds one item to the shopping list.",
                slots = listOf(ActionSlot(ITEM, question = "What should I add?")),
                examples =
                    listOf(
                        "add {item} to my shopping list",
                        "put {item} on the shopping list",
                        "I need to buy {item}",
                    ),
            ),
            AssistantAction(
                id = MARK_BOUGHT,
                name = "Mark as bought",
                description = "Marks an item on the shopping list as bought.",
                slots = listOf(ActionSlot(ITEM)),
                examples =
                    listOf(
                        "mark {item} as bought",
                        "I bought {item}",
                        "I picked up {item}",
                    ),
            ),
            AssistantAction(
                id = CLEAR,
                name = "Clear the shopping list",
                description = "Removes everything from the shopping list.",
                examples =
                    listOf(
                        "clear my shopping list",
                        "empty the shopping list",
                        "delete my shopping list",
                    ),
                effect = ActionEffect.CONFIRM,
            ),
        )

    override suspend fun perform(request: ActionRequest): ActionResult {
        val item = request[ITEM]?.trim().orEmpty()
        return when (request.actionId) {
            ADD_ITEM -> {
                val id = add(item)
                ActionResult.done("Added $item to your shopping list.", link(id), undo = id)
            }
            MARK_BOUGHT -> markBought(item, request[ID])
            CLEAR -> {
                entries.clear()
                onChange()
                ActionResult.done("Your shopping list is empty.")
            }
            else -> ActionResult.failed("")
        }
    }

    override suspend fun undo(token: String): ActionResult {
        val entry = entries.firstOrNull { it.id == token }
        if (entry == null || !entries.remove(entry))
            return ActionResult.failed("It's gone already.")
        onChange()
        return ActionResult.done("Took ${entry.name} off your shopping list.")
    }

    fun add(name: String): String {
        val entry = Entry(UUID.randomUUID().toString(), name, System.currentTimeMillis(), false)
        entries += entry
        onChange()
        onAdded(entry.id, entry.name)
        return entry.id
    }

    fun name(id: String): String? = entries.firstOrNull { it.id == id }?.name

    /** Asks which one when several are named like it. */
    private fun markBought(name: String, id: String?): ActionResult {
        val open = entries.filter { !it.bought }
        val found =
            if (id != null) open.filter { it.id == id }
            else
                open
                    .filter { it.name.equals(name, ignoreCase = true) }
                    .ifEmpty {
                        open.filter { it.name.contains(name, ignoreCase = true) }
                    }
        if (found.isEmpty()) return ActionResult.failed("$name isn't on your shopping list.")
        if (found.size > 1) {
            val options = found.take(MOST_OPTIONS).map { ActionOption(it.name, mapOf(ID to it.id)) }
            return ActionResult.choose("Which one did you buy?", options)
        }
        val entry = found.single()
        entries[entries.indexOf(entry)] = Entry(entry.id, entry.name, entry.added, bought = true)
        onChange()
        return ActionResult.done("Marked ${entry.name} as bought.")
    }

    companion object {
        const val TYPE = "shopping_item"
        private const val BOUGHT = "bought"
        private const val ADD_ITEM = "shopping.add"
        private const val MARK_BOUGHT = "shopping.bought"
        private const val CLEAR = "shopping.clear"
        private const val ITEM = "item"
        private const val ID = "id"
        private const val MOST_OPTIONS = 6

        fun link(id: String) = "veyasample://item/$id"
    }
}
