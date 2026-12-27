// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import org.prauga.assistant.sdk.protocol.Protocol

/**
 * Something the assistant can do in your app when the user asks for it, such as "add milk to my
 * shopping list".
 *
 * @property id a stable identifier: lowercase letters, digits, `.`, `_` or `-`, starting with a
 *   letter. Keep it across app versions; the assistant remembers actions by it.
 * @property name what the action does, shown to the user ("Add to shopping list").
 * @property description one line saying when the action is the right one.
 * @property slots the details the action takes from the request.
 * @property examples 3 to 10 requests that mean this action, written as a user would say them.
 *   `{slot}` marks where a slot's value goes: "add {item} to my shopping list". Each slot appears
 *   at most once per example.
 * @property effect what running it does; [ActionEffect.CONFIRM] makes the assistant ask first.
 */
public data class AssistantAction(
    val id: String,
    val name: String,
    val description: String,
    val slots: List<ActionSlot> = emptyList(),
    val examples: List<String>,
    val effect: ActionEffect = ActionEffect.CHANGES,
) {
    init {
        require(ID.matches(id) && id.length <= Protocol.MAX_ACTION_ID_CHARS) {
            "Action id \"$id\" must be lowercase letters, digits, '.', '_' or '-'"
        }
        require(name.isNotBlank() && name.length <= Protocol.MAX_ACTION_NAME_CHARS) {
            "Action $id needs a name of at most ${Protocol.MAX_ACTION_NAME_CHARS} characters"
        }
        require(description.length <= Protocol.MAX_DESCRIPTION_CHARS && '\n' !in description) {
            "Action $id needs a one-line description"
        }
        require(slots.size <= Protocol.MAX_SLOTS) {
            "Action $id has more than ${Protocol.MAX_SLOTS} slots"
        }
        require(slots.map { it.name }.toSet().size == slots.size) {
            "Action $id names a slot twice"
        }
        require(examples.size in Protocol.MIN_EXAMPLES..Protocol.MAX_EXAMPLES) {
            "Action $id needs ${Protocol.MIN_EXAMPLES} to ${Protocol.MAX_EXAMPLES} examples"
        }
        val declared = slots.mapTo(HashSet()) { it.name }
        examples.forEach { example ->
            require(example.isNotBlank() && example.length <= Protocol.MAX_EXAMPLE_CHARS) {
                "Example \"$example\" of action $id is empty or too long"
            }
            require('|' !in example && '\n' !in example) {
                "Example \"$example\" of action $id has a '|' or a line break"
            }
            val used = PLACEHOLDER.findAll(example).map { it.groupValues[1] }.toList()
            require(used.all { it in declared }) {
                "Example \"$example\" of action $id uses a slot it doesn't declare"
            }
            require(used.size == used.toSet().size) {
                "Example \"$example\" of action $id uses a slot twice"
            }
            val rest = PLACEHOLDER.replace(example, " ")
            require('{' !in rest && '}' !in rest && rest.any { it.isLetterOrDigit() }) {
                "Example \"$example\" of action $id needs words besides its {slots}"
            }
        }
    }

    private companion object {
        val ID = Regex("[a-z][a-z0-9._-]*")
        val PLACEHOLDER = Regex("\\{([a-z][a-z0-9]*)\\}")
    }
}

/**
 * A detail an action takes from the request, such as the item in "add milk to my shopping list".
 *
 * @property name lowercase letters and digits, starting with a letter (`item`, `list2`).
 * @property kind what it holds; the assistant reads it, so [ActionRequest.value] has a number, a
 *   date or a time and not only the words.
 * @property required whether the assistant asks for it when the request leaves it out.
 * @property question what it asks then, such as "What should I add?"; it makes one up without.
 * @property choices the values it can take, offered with the question; empty for anything.
 */
public data class ActionSlot(
    val name: String,
    val kind: SlotKind = SlotKind.TEXT,
    val required: Boolean = true,
    val question: String? = null,
    val choices: List<String> = emptyList(),
) {
    init {
        require(question == null || question.length in 1..Protocol.MAX_QUESTION_CHARS) {
            "The question of slot $name is empty or too long"
        }
        require(choices.size <= Protocol.MAX_SLOT_CHOICES) { "Slot $name has too many choices" }
        require(choices.all { it.isNotBlank() && it.length <= Protocol.MAX_CHOICE_CHARS }) {
            "A choice of slot $name is empty or too long"
        }
        require(NAME.matches(name) && name.length <= Protocol.MAX_SLOT_NAME_CHARS) {
            "Slot name \"$name\" must be a lowercase letter followed by lowercase letters or digits"
        }
    }

    private companion object {
        val NAME = Regex("[a-z][a-z0-9]*")
    }
}

/** What kind of value a slot holds; the assistant reads requests with it in mind. */
public enum class SlotKind(internal val id: String) {
    TEXT(Protocol.SLOT_TEXT),
    NUMBER(Protocol.SLOT_NUMBER),
    DURATION(Protocol.SLOT_DURATION),
    TIME(Protocol.SLOT_TIME),
    DATE(Protocol.SLOT_DATE),
    PERSON(Protocol.SLOT_PERSON),
    PLACE(Protocol.SLOT_PLACE),
}

/** What running an action does. */
public enum class ActionEffect(internal val code: Int) {
    /** Only shows or looks something up. */
    READS(Protocol.EFFECT_READS),

    /** Changes something the user can easily change back. */
    CHANGES(Protocol.EFFECT_CHANGES),

    /**
     * Sends, pays, deletes or anything else hard to take back: the assistant asks the user before
     * it runs. An assistant too old to ask is not offered the action.
     */
    CONFIRM(Protocol.EFFECT_CONFIRM),
}
