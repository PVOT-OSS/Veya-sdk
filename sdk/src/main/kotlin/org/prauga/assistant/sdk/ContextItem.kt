// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/**
 * One piece of your app's data that the assistant may show, such as a shopping list entry.
 *
 * @property id stable for the item; signals about it use the same id.
 * @property type the [ContextType.id] this item belongs to.
 * @property title the line the user sees; cut to 200 characters.
 * @property timestamp when the item was made or last changed, in epoch milliseconds; the user sees
 *   its age.
 * @property sensitivity how private the item is; items above what the user allowed never reach the
 *   assistant's replies.
 * @property content more text, shown after the title and used for summaries; cut to 2000
 *   characters.
 * @property expiresAt when the item stops being true, in epoch milliseconds, or null if never.
 * @property metadata up to 16 entries of at most 200 characters each. Never shown to the user; a
 *   key mapped to `"true"` sets the [ContextFlag] with that key.
 * @property link a URI that opens the item in your app (`myapp://item/42`), or null. The assistant
 *   offers it after an answer and opens it with `ACTION_VIEW` in your app only, so an exported
 *   activity must take it.
 */
public data class ContextItem(
    val id: String,
    val type: String,
    val title: String,
    val timestamp: Long,
    val sensitivity: Sensitivity,
    val content: String = "",
    val expiresAt: Long? = null,
    val metadata: Map<String, String> = emptyMap(),
    val link: String? = null,
) {
    init {
        checkLink(link)
    }
}

/** How private an item or signal is, from least to most. */
public enum class Sensitivity {
    /** Fine for anyone to see, such as a public event. */
    PUBLIC,

    /** About the user, such as their shopping list. */
    PERSONAL,

    /** Could harm the user if seen, such as health or money. */
    SENSITIVE,
}

/**
 * What the assistant asks your [ContextProvider] for.
 *
 * @property text words the user said to narrow the request ("milk" in "search my groceries for
 *   milk"), or null for anything. Prefer items that match; the assistant ranks them again.
 * @property types the [ContextType.id]s asked for; empty means any of yours.
 * @property since only items with a timestamp at or after this, in epoch milliseconds, or null.
 * @property limit the most items to return, 1 to 500.
 */
public data class ContextQuery(
    val text: String?,
    val types: Set<String>,
    val since: Long?,
    val limit: Int,
)
