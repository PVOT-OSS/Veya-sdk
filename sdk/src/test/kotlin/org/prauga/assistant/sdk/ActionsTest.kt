// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.content.Context
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.assistant.sdk.protocol.ActionReplyParcel
import org.prauga.assistant.sdk.protocol.ActionRequestParcel
import org.prauga.assistant.sdk.protocol.IActionCallback
import org.prauga.assistant.sdk.protocol.IContextProvider
import org.prauga.assistant.sdk.protocol.Protocol
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActionsTest {
    private val add =
        AssistantAction(
            id = "list.add",
            name = "Add to shopping list",
            description = "Adds an item to a shopping list",
            slots = listOf(ActionSlot("item"), ActionSlot("count", SlotKind.NUMBER)),
            examples =
                listOf(
                    "add {item} to my shopping list",
                    "put {count} {item} on the list",
                    "buy {item}",
                ),
        )

    private val provider =
        object : ActionProvider {
            var asked: Map<String, String>? = null
            var runs = 0

            override val actions = listOf(add)

            override suspend fun perform(request: ActionRequest): ActionResult {
                asked = request.texts
                runs++
                return when (request["item"]) {
                    "boom" -> error("broken")
                    "nothing" -> ActionResult.failed("No list is open.")
                    else -> ActionResult.done("  Added ${request["item"]}.  ")
                }
            }
        }

    @After fun forget() = AssistantSDK.unregisterActionProvider()

    private val runner = ActionRunner()

    private fun run(
        provider: ActionProvider,
        actionId: String,
        names: Array<String?> = emptyArray(),
        texts: Array<String?> = emptyArray(),
        id: String = "",
        confirmed: Boolean = false,
        undo: String? = null,
    ): ActionReplyParcel {
        val replies = ArrayList<ActionReplyParcel>()
        @Suppress("UNCHECKED_CAST")
        val request =
            ActionRequestParcel(
                id,
                actionId,
                names as Array<String>,
                texts as Array<String>,
                emptyArray(),
                confirmed,
                undo,
            )
        runner.run(provider, request) { replies += it }
        return replies.single()
    }

    @Test
    fun actionsBecomeParcelsWithTheirSlotKinds() {
        val parcel = add.toParcel()
        assertEquals("list.add", parcel.id)
        assertEquals("Add to shopping list", parcel.name)
        assertArrayEquals(arrayOf("item", "count"), parcel.slotNames)
        assertArrayEquals(arrayOf(Protocol.SLOT_TEXT, Protocol.SLOT_NUMBER), parcel.slotKinds)
        assertEquals(3, parcel.examples.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tooFewExamplesAreRejected() {
        add.copy(examples = listOf("add {item}", "buy {item}"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun examplesMayOnlyUseDeclaredSlots() {
        add.copy(examples = listOf("add {item}", "buy {item}", "order {thing}"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aSlotAppearsOnceInAnExample() {
        add.copy(examples = listOf("add {item}", "buy {item}", "{item} and {item}"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun anExampleIsMoreThanItsSlots() {
        add.copy(examples = listOf("add {item}", "buy {item}", "{item}"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun strayBracesAreRejected() {
        add.copy(examples = listOf("add {item}", "buy {item}", "get {Item}"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun idsAreLowercase() {
        add.copy(id = "List.Add")
    }

    @Test(expected = IllegalArgumentException::class)
    fun slotNamesStartWithALetter() {
        ActionSlot("1st")
    }

    @Test
    fun performingPassesTheSlotsAndTrimsTheResult() {
        val outcome = run(provider, "list.add", arrayOf("item", "count"), arrayOf("milk", "2"))
        assertEquals(Protocol.ACTION_DONE, outcome.status)
        assertEquals("Added milk.", outcome.text)
        assertEquals(mapOf("item" to "milk", "count" to "2"), provider.asked)
    }

    @Test
    fun failuresAndCrashesAreReportedNotThrown() {
        val failed = run(provider, "list.add", arrayOf("item"), arrayOf("nothing"))
        assertEquals(Protocol.ACTION_FAILED, failed.status)
        assertEquals("No list is open.", failed.text)
        val crashed = run(provider, "list.add", arrayOf("item"), arrayOf("boom"))
        assertEquals(Protocol.ACTION_FAILED, crashed.status)
        assertEquals("", crashed.text)
    }

    @Test
    fun aProviderThatCrashesListingItsActionsStillAnswers() {
        val broken =
            object : ActionProvider {
                override val actions: List<AssistantAction>
                    get() = error("not ready")

                override suspend fun perform(request: ActionRequest) = ActionResult.done("")
            }
        val outcome = run(broken, "list.add")
        assertEquals(Protocol.ACTION_FAILED, outcome.status)
    }

    @Test
    fun missingSlotNamesOrValuesAreSkipped() {
        val outcome =
            run(
                provider,
                "list.add",
                arrayOf("item", null, "count"),
                arrayOf("milk", "x", null),
            )
        assertEquals(Protocol.ACTION_DONE, outcome.status)
        assertEquals(mapOf("item" to "milk"), provider.asked)
    }

    @Test
    fun unknownActionsAreNotRun() {
        val outcome = run(provider, "list.remove")
        assertEquals(Protocol.ACTION_UNKNOWN, outcome.status)
        assertEquals(null, provider.asked)
    }

    @Test
    fun untrustedCallersSeeNoActionsAndCannotRunThem() {
        AssistantSDK.registerActionProvider(provider)
        val service = Robolectric.buildService(ContextProviderService::class.java).create().get()
        val remote = IContextProvider.Stub.asInterface(service.onBind(null))
        assertEquals(Protocol.VERSION, remote.protocolVersion())
        assertEquals(0, remote.actions().size)
        var status = -1
        remote.perform(
            "list.add",
            arrayOf("item"),
            arrayOf("milk"),
            object : IActionCallback.Stub() {
                override fun onResult(code: Int, text: String?) {
                    status = code
                }
            },
        )
        assertEquals(Protocol.ACTION_REFUSED, status)
        assertEquals(null, provider.asked)
    }

    @Test
    fun aRequestSentAgainIsAnsweredButNotRunAgain() {
        val names = arrayOf<String?>("item")
        val first = run(provider, "list.add", names, arrayOf("milk"), id = "r1")
        val again = run(provider, "list.add", names, arrayOf("milk"), id = "r1")
        assertEquals("Added milk.", again.text)
        assertEquals(first.status, again.status)
        assertEquals(1, provider.runs)
        run(provider, "list.add", names, arrayOf("milk"), id = "r2")
        assertEquals(2, provider.runs)
    }

    @Test
    fun aRepeatWhileTheFirstStillRunsGetsTheSameAnswer() {
        var finish: Continuation<ActionResult>? = null
        val slow =
            object : ActionProvider {
                override val actions = listOf(add)

                override suspend fun perform(request: ActionRequest): ActionResult =
                    suspendCoroutine {
                        finish = it
                    }
            }
        val request = ActionRequestParcel("r", "list.add", emptyArray(), emptyArray(), emptyArray())
        val replies = ArrayList<String>()
        runner.run(slow, request) { replies += it.text }
        runner.run(slow, request) { replies += it.text }
        assertEquals(emptyList<String>(), replies)
        finish?.resume(ActionResult.done("Done."))
        assertEquals(listOf("Done.", "Done."), replies)
    }

    @Test
    fun aRiskyActionRunsOnlyOnceTheUserConfirmed() {
        val risky =
            object : ActionProvider by provider {
                override val actions = listOf(add.copy(effect = ActionEffect.CONFIRM))
            }
        assertEquals(Protocol.ACTION_REFUSED, run(risky, "list.add").status)
        assertEquals(0, provider.runs)
        assertEquals(Protocol.ACTION_DONE, run(risky, "list.add", confirmed = true).status)
    }

    @Test
    fun choicesUndoAndLinksReachTheAssistant() {
        val full =
            object : ActionProvider {
                override val actions = listOf(add)

                override suspend fun perform(request: ActionRequest) =
                    if (request["id"] == null)
                        ActionResult.choose(
                            "Which?",
                            listOf(ActionOption("Sam", mapOf("id" to "7"))),
                        )
                    else ActionResult.done("Done.", link = "app://7", undo = "u7")

                override suspend fun undo(token: String) = ActionResult.done("Took back $token.")
            }
        val asked = run(full, "list.add")
        assertEquals(Protocol.ACTION_CHOOSE, asked.status)
        assertEquals("Sam", asked.options.single().label)
        val done = run(full, "list.add", arrayOf("id"), arrayOf("7"))
        assertEquals(listOf("app://7", "u7"), listOf(done.link, done.undo))
        assertEquals("Took back u7.", run(full, "", undo = "u7").text)
    }

    @Test
    fun assistantsTooOldToAskAreNotOfferedRiskyActions() {
        AssistantSDK.registerActionProvider(
            object : ActionProvider by provider {
                override val actions =
                    listOf(add, add.copy(id = "list.clear", effect = ActionEffect.CONFIRM))
            },
        )
        val app = ApplicationProvider.getApplicationContext<Context>()
        val packages = shadowOf(app.packageManager)
        packages.setPackagesForUid(Process.myUid(), app.packageName)
        val key = arrayOf(Signature("00"))
        val signing = Shadow.newInstanceOf(SigningInfo::class.java)
        shadowOf(signing).setSignatures(key)
        packages.getInternalMutablePackageInfo(app.packageName).apply {
            @Suppress("DEPRECATION")
            signatures = key
            signingInfo = signing
        }
        AssistantSDK.configure(AssistantConfig(assistantPackages = setOf(app.packageName)))
        try {
            val service =
                Robolectric.buildService(ContextProviderService::class.java).create().get()
            val remote = IContextProvider.Stub.asInterface(service.onBind(null))
            assertEquals(listOf("list.add"), remote.actions().map { it.id })
            assertEquals(2, remote.offers(Protocol.VERSION).size)
            assertEquals(true, remote.trustsCaller())
        } finally {
            AssistantSDK.configure(AssistantConfig())
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun aLinkIsAUri() {
        ActionResult.done("", link = "not a link")
    }

    @Test
    fun theShortFormOffersTheSame() {
        AssistantSDK.register {
            type("note", "Notes", "memos")
            items { query ->
                listOf(ContextItem("1", "note", query.text.orEmpty(), 0L, Sensitivity.PERSONAL))
            }
            action("note.add", "Add a note") {
                slot("text", question = "What should it say?")
                example("add a note {text}", "note {text}", "write down {text}")
                perform { ActionResult.done("Noted ${it["text"]}.") }
            }
        }
        val offered = requireNotNull(AssistantSDK.actionProvider())
        assertEquals("Noted milk.", run(offered, "note.add", arrayOf("text"), arrayOf("milk")).text)
        val shared = requireNotNull(AssistantSDK.provider())
        assertEquals(listOf("Notes", "memos"), shared.types.single().synonyms)
        val found = await(1_000) { shared.query(ContextQuery("tea", emptySet(), null, 5)) }
        assertEquals("tea", found?.getOrNull()?.single()?.title)
        AssistantSDK.unregisterContextProvider()
    }
}
