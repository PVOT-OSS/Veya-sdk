// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import org.prauga.assistant.sdk.protocol.Protocol

/** The actions an app offers the assistant, and what runs them. */
public interface ActionProvider {
    public val actions: List<AssistantAction>

    /**
     * Runs one of [actions] the user asked for. Called on a background thread; return within a few
     * seconds, or the assistant tells the user the app did not answer.
     */
    public suspend fun perform(request: ActionRequest): ActionResult

    /** Takes back an action whose result had this [token] as its [ActionResult.undo]. */
    public suspend fun undo(token: String): ActionResult = ActionResult.failed("")
}

/**
 * A request to run an action.
 *
 * @property id names this request. The SDK runs a request once and answers a repeated one with the
 *   same result, for as long as the app's process lives.
 * @property actionId the [AssistantAction.id] to run.
 * @property texts by slot name, what the user said, with their capitals.
 * @property values by slot name, what the assistant read in it; see [value].
 */
public class ActionRequest(
    public val id: String,
    public val actionId: String,
    public val texts: Map<String, String> = emptyMap(),
    public val values: Map<String, String> = emptyMap(),
) {
    /** What the user said for [slot], or null when they left it out. */
    public operator fun get(slot: String): String? = texts[slot]

    /**
     * What the assistant read in [slot] by its [SlotKind], or null when it could not: a decimal
     * number, a duration in seconds, a date as `2026-12-31`, or a time as `18:30`, with its day
     * when the user said one: `2026-12-31T18:30`.
     */
    public fun value(slot: String): String? = values[slot]

    /** The number in a [SlotKind.NUMBER] slot, or the seconds in a [SlotKind.DURATION] one. */
    public fun number(slot: String): Double? = value(slot)?.toDoubleOrNull()

    override fun toString(): String = "ActionRequest($actionId)"
}

/** What came of an action. Make one with [done], [failed] or [choose]. */
public class ActionResult
private constructor(
    /** A short sentence for the user, or the question [options] answer. */
    public val text: String,
    public val succeeded: Boolean,
    /** Where in your app to see the result; see [ContextItem.link]. */
    public val link: String? = null,
    /** What [ActionProvider.undo] gets when the user takes the action back; null for no undo. */
    public val undo: String? = null,
    public val options: List<ActionOption> = emptyList(),
) {
    override fun toString(): String = "ActionResult(succeeded=$succeeded, options=${options.size})"

    public companion object {
        /** It worked; [text] says what was done, such as "Added milk to Groceries." */
        public fun done(text: String, link: String? = null, undo: String? = null): ActionResult {
            checkLink(link)
            require(undo == null || undo.length in 1..Protocol.MAX_TOKEN_CHARS) {
                "An undo token is 1 to ${Protocol.MAX_TOKEN_CHARS} characters"
            }
            return ActionResult(text, succeeded = true, link = link, undo = undo)
        }

        /** It could not be done; [text] says why. */
        public fun failed(text: String): ActionResult = ActionResult(text, succeeded = false)

        /**
         * Nothing was done yet: several things fit, so the assistant asks [question] and runs the
         * action again with the slots of the option the user picks.
         */
        public fun choose(question: String, options: List<ActionOption>): ActionResult {
            require(question.isNotBlank() && question.length <= Protocol.MAX_RESULT_CHARS) {
                "A question is 1 to ${Protocol.MAX_RESULT_CHARS} characters"
            }
            require(options.size in 1..Protocol.MAX_OPTIONS) {
                "Offer 1 to ${Protocol.MAX_OPTIONS} options"
            }
            return ActionResult(question, succeeded = false, options = options)
        }
    }
}

/**
 * Something to pick after [ActionResult.choose].
 *
 * @property label what the user sees.
 * @property slots the slots it fills when picked, such as the id of the contact meant; they need
 *   not be slots the action declares.
 */
public class ActionOption(public val label: String, public val slots: Map<String, String>) {
    init {
        require(label.isNotBlank() && label.length <= Protocol.MAX_CHOICE_CHARS) {
            "An option's label is 1 to ${Protocol.MAX_CHOICE_CHARS} characters"
        }
        require(slots.isNotEmpty() && slots.size <= Protocol.MAX_SLOTS) {
            "An option fills 1 to ${Protocol.MAX_SLOTS} slots"
        }
    }
}

internal fun checkLink(link: String?) {
    require(link == null || (link.length <= Protocol.MAX_LINK_CHARS && LINK.matches(link))) {
        "A link is a URI your app opens, at most ${Protocol.MAX_LINK_CHARS} characters"
    }
}

private val LINK = Regex("[A-Za-z][A-Za-z0-9+.-]*:\\S+")
