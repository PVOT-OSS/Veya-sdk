// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/**
 * A kind of item your app shares, with the words people use for it.
 *
 * @property id stable across app versions; at most 64 characters. Items and signals name it.
 * @property label what the user sees for this kind of item in the assistant's settings.
 * @property synonyms phrases that mean this kind of item ("shopping list", "groceries"), matched
 *   as whole phrases without case; up to 16 of at most 40 characters.
 * @property flags yes-or-no properties of an item that people ask about; up to 8.
 */
public data class ContextType(
    val id: String,
    val label: String,
    val synonyms: List<String> = emptyList(),
    val flags: List<ContextFlag> = emptyList(),
)

/**
 * A yes-or-no property of an item, such as "bought". An item has it when its
 * [ContextItem.metadata] maps [key] to `"true"`.
 *
 * @property synonyms words for the property ("bought", "picked up"); up to 16 of at most 40
 *   characters.
 */
public data class ContextFlag(val key: String, val synonyms: List<String>)
