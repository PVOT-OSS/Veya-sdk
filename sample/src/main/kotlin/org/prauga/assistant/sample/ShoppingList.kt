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
 * "groceries"), answers "what's on my shopping list", and offers one action: adding an item.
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
            )
        )

    override fun perform(actionId: String, slots: Map<String, String>): ActionResult {
        if (actionId != ADD_ITEM) return ActionResult.failed("")
        val item = slots[ITEM]?.trim().orEmpty()
        if (item.isEmpty()) return ActionResult.failed("Say what to add.")
        add(item)
        return ActionResult.done("Added $item to your shopping list.")
    }

    fun add(name: String) {
        val entry = Entry(UUID.randomUUID().toString(), name, System.currentTimeMillis(), false)
        entries += entry
        onChange()
        onAdded(entry.id, entry.name)
    }

    companion object {
        const val TYPE = "shopping_item"
        private const val BOUGHT = "bought"
        private const val ADD_ITEM = "shopping.add"
        private const val ITEM = "item"
    }
}
