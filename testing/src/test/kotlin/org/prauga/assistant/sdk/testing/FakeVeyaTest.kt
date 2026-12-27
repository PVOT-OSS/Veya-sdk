// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.testing

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
import org.prauga.assistant.sdk.ContextType
import org.prauga.assistant.sdk.Sensitivity

class FakeVeyaTest {
    private val list = ArrayList<String>()

    private val app =
        object : ActionProvider, ContextProvider {
            override val types = listOf(ContextType("item", "List"))
            override val maxSensitivity = Sensitivity.PERSONAL
            override val actions =
                listOf(
                    AssistantAction(
                        "add",
                        "Add",
                        "",
                        listOf(ActionSlot("item")),
                        listOf("add {item}", "add {item} to my list", "add something"),
                    ),
                    AssistantAction(
                        "clear",
                        "Clear",
                        "",
                        examples = listOf("clear my list", "empty my list", "delete my list"),
                        effect = ActionEffect.CONFIRM,
                    ),
                )

            override suspend fun query(query: ContextQuery) =
                listOf(item("a", Sensitivity.PERSONAL), item("b", Sensitivity.SENSITIVE))

            override suspend fun perform(request: ActionRequest): ActionResult {
                if (request.actionId == "clear") list.clear()
                else if (request["item"] == "milk" && request["kind"] == null)
                    return ActionResult.choose(
                        "Which milk?",
                        listOf(ActionOption("Oat", mapOf("kind" to "oat"))),
                    )
                else list += listOfNotNull(request["kind"], request["item"]).joinToString(" ")
                return ActionResult.done("Done.", undo = "last")
            }

            override suspend fun undo(token: String): ActionResult {
                list.removeAt(list.lastIndex)
                return ActionResult.done("")
            }
        }

    private val veya = FakeVeya(app, app)

    private fun item(id: String, sensitivity: Sensitivity) =
        ContextItem(id, "item", id, 1L, sensitivity)

    private fun <T> now(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return requireNotNull(result).getOrThrow()
    }

    @Test
    fun theWordiestExampleWinsAndKeepsCapitals() {
        val said = now { veya.say("Add Oat Bread to my list.") } as Said.Ran
        assertEquals("Oat Bread", said.request["item"])
        now { veya.undo(said) }
        assertEquals(emptyList<String>(), list)
    }

    @Test
    fun missingDetailsUnknownRequestsAndNoAreNotRun() {
        list += "eggs"
        assertEquals("item", (now { veya.say("add something") } as Said.Missing).slot.name)
        assertEquals(Said.NotUnderstood, now { veya.say("sing") })
        assertTrue(now { veya.say("clear my list", confirm = false) } is Said.Declined)
        assertEquals(listOf("eggs"), list)
        now { veya.say("clear my list") }
        assertEquals(emptyList<String>(), list)
    }

    @Test
    fun pickingAnOptionRunsTheActionWithIt() {
        val said = now { veya.say("add milk") } as Said.Ran
        now { veya.pick(said, said.result.options.single()) }
        assertEquals(listOf("oat milk"), list)
    }

    @Test
    fun itemsAboveTheCeilingAreDropped() {
        assertEquals(listOf("a"), now { veya.ask() }.map { it.id })
    }
}
