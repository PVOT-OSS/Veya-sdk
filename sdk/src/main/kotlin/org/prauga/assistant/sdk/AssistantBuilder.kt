// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

@DslMarker internal annotation class AssistantDsl

/**
 * What your app offers, in short:
 * ```
 * AssistantSDK.register {
 *     type("shopping_item", "Shopping list", "groceries", "things to buy")
 *     items { query -> list.find(query) }
 *     action("shopping.add", "Add to shopping list") {
 *         slot("item", question = "What should I add?")
 *         example("add {item} to my shopping list", "buy {item}", "I need {item}")
 *         perform { ActionResult.done("Added ${list.add(it["item"])}.") }
 *     }
 * }
 * ```
 */
@AssistantDsl
public class AssistantBuilder internal constructor() {
    /** The most sensitive kind of item you ever return; anything above it is dropped. */
    public var maxSensitivity: Sensitivity = Sensitivity.PERSONAL

    private val types = ArrayList<ContextType>()
    private var items: (suspend (ContextQuery) -> List<ContextItem>)? = null
    private val actions = LinkedHashMap<String, ActionBuilder>()
    private var undo: suspend (String) -> ActionResult = { ActionResult.failed("") }

    /** Adds a kind of item; [label] and [synonyms] are the words people use for it. */
    public fun type(
        id: String,
        label: String,
        vararg synonyms: String,
        flags: List<ContextFlag> = emptyList(),
    ) {
        val words = (listOf(label) + synonyms).distinctBy { it.lowercase() }
        types += ContextType(id, label, words, flags)
    }

    /** Answers with your data; see [ContextProvider.query]. */
    public fun items(query: suspend (ContextQuery) -> List<ContextItem>) {
        items = query
    }

    /** Offers an action; see [AssistantAction]. */
    public fun action(id: String, name: String, build: ActionBuilder.() -> Unit) {
        require(id !in actions) { "Action $id is there twice" }
        actions[id] = ActionBuilder(id, name).apply(build)
    }

    /** Takes back an action; see [ActionProvider.undo]. */
    public fun undo(undo: suspend (token: String) -> ActionResult) {
        this.undo = undo
    }

    internal fun contextProvider(): ContextProvider? {
        val find = items ?: return null
        val shared = types.toList()
        val ceiling = maxSensitivity
        return object : ContextProvider {
            override val types = shared
            override val maxSensitivity = ceiling

            override suspend fun query(query: ContextQuery) = find(query)
        }
    }

    internal fun actionProvider(): ActionProvider? {
        if (actions.isEmpty()) return null
        val offered = actions.values.map { it.build() }
        val runs = actions.mapValues { it.value.run() }
        val takeBack = undo
        return object : ActionProvider {
            override val actions = offered

            override suspend fun perform(request: ActionRequest) =
                runs.getValue(request.actionId)(request)

            override suspend fun undo(token: String) = takeBack(token)
        }
    }
}

/** One action of an [AssistantBuilder]. */
@AssistantDsl
public class ActionBuilder internal constructor(private val id: String, private val name: String) {
    /** One line saying when the action is the right one; its name by default. */
    public var description: String = name

    public var effect: ActionEffect = ActionEffect.CHANGES

    private val slots = ArrayList<ActionSlot>()
    private val examples = ArrayList<String>()
    private var perform: (suspend (ActionRequest) -> ActionResult)? = null

    /** Adds a detail; see [ActionSlot]. */
    public fun slot(
        name: String,
        kind: SlotKind = SlotKind.TEXT,
        required: Boolean = true,
        question: String? = null,
        choices: List<String> = emptyList(),
    ) {
        slots += ActionSlot(name, kind, required, question, choices)
    }

    /** Adds requests that mean this action; it needs at least three. */
    public fun example(vararg requests: String) {
        examples += requests
    }

    /** Runs the action; see [ActionProvider.perform]. */
    public fun perform(run: suspend (ActionRequest) -> ActionResult) {
        perform = run
    }

    internal fun build() =
        AssistantAction(id, name, description, slots.toList(), examples.toList(), effect)

    internal fun run() = requireNotNull(perform) { "Action $id does nothing: add perform { }" }
}
