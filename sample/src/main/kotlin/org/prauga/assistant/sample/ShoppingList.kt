// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import org.prauga.assistant.sdk.ActionProvider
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
 * "groceries") and for bought items, answers "what's on my shopping list", and offers two
 * actions: adding an item and marking one bought.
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
            )
        )

    override val maxSensitivity: Sensitivity = Sensitivity.PERSONAL

    override fun query(query: ContextQuery): List<ContextItem> {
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
                slots = listOf(ActionSlot(ITEM)),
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
        )

    override fun perform(actionId: String, slots: Map<String, String>): ActionResult {
        val item = slots[ITEM]?.trim().orEmpty()
        return when (actionId) {
            ADD_ITEM ->
                if (item.isEmpty()) ActionResult.failed("Say what to add.")
                else {
                    add(item)
                    ActionResult.done("Added $item to your shopping list.")
                }
            MARK_BOUGHT ->
                if (markBought(item)) ActionResult.done("Marked $item as bought.")
                else ActionResult.failed("$item isn't on your shopping list.")
            else -> ActionResult.failed("")
        }
    }

    fun add(name: String) {
        val entry = Entry(UUID.randomUUID().toString(), name, System.currentTimeMillis(), false)
        entries += entry
        onChange()
        onAdded(entry.id, entry.name)
    }

    private fun markBought(name: String): Boolean {
        val entry =
            entries.firstOrNull { !it.bought && it.name.equals(name, ignoreCase = true) }
                ?: return false
        entries[entries.indexOf(entry)] = Entry(entry.id, entry.name, entry.added, bought = true)
        onChange()
        return true
    }

    companion object {
        const val TYPE = "shopping_item"
        private const val BOUGHT = "bought"
        private const val ADD_ITEM = "shopping.add"
        private const val MARK_BOUGHT = "shopping.bought"
        private const val ITEM = "item"
    }
}
