<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Actions

An `ActionProvider` lets the user ask Veya to do something in your app: "add milk to my shopping
list", "mark eggs as bought".

```kotlin
class ShoppingList : ActionProvider {
    override val actions =
        listOf(
            AssistantAction(
                id = "shopping.add",
                name = "Add to shopping list",
                description = "Adds one item to the shopping list.",
                slots = listOf(ActionSlot("item", SlotKind.TEXT)),
                examples =
                    listOf(
                        "add {item} to my shopping list",
                        "put {item} on the shopping list",
                        "I need to buy {item}",
                    ),
            )
        )

    override suspend fun perform(request: ActionRequest): ActionResult {
        val item = request["item"] ?: return ActionResult.failed("Say what to add.")
        val id = add(item)
        return ActionResult.done("Added $item to your shopping list.", undo = id)
    }
}

AssistantSDK.registerActionProvider(ShoppingList())
```

## Declaring actions

| Field | Rules |
| --- | --- |
| `id` | Lowercase letters, digits, `.`, `_` or `-`, starting with a letter; at most 64 characters. Keep it across versions. |
| `name` | Shown to the user, at most 60 characters. |
| `description` | One line, at most 200 characters. |
| `slots` | Up to 8 `ActionSlot`s. A slot name is a lowercase letter followed by lowercase letters or digits. |
| `effect` | `READS`, `CHANGES` (the default) or `CONFIRM`; see [Asking first](#asking-first). |
| `examples` | 3 to 10 requests, each at most 120 characters, with no `|` or line break. `{slot}` marks where a slot's value goes; each slot at most once per example, and each example needs words besides its slots. |

The constructors check all of this, so a mistake throws when your app starts instead of failing
when the user asks. Up to 32 actions are offered.

## How Veya matches a request

Veya reads your actions each time it binds your app. Today it matches a request against your
examples as patterns: the words must match an example, and each `{slot}` takes the words in its
place, with the user's capitals ("add Oat milk to my shopping list" gives `item = "Oat milk"`).
Write examples the way people talk, and cover the common phrasings: they are all Veya has.

Veya's own features win when both fit, so "set an alarm" stays Veya's.

## Slots

| Field | Use |
| --- | --- |
| `required` | Veya asks for a required slot the request left out; an optional one it leaves out of `texts`. |
| `question` | What it asks: "What should I add?". Without one it makes one up from the names. |
| `choices` | Up to 12 answers to tap. The user may still type another, so check the value. |
| `kind` | How Veya reads the words: |

`request["item"]` is what the user said. `request.value("when")` is what Veya read in it, or null
when it could not, so fall back to the words:

| `SlotKind` | "said" gives |
| --- | --- |
| `NUMBER` | "two" gives `2` |
| `DURATION` | "half an hour" gives `1800`, in seconds |
| `TIME` | "6:30 pm" gives `18:30`; "tomorrow at 6:30 pm" gives the day too, `2026-12-31T18:30` |
| `DATE` | "31 December" gives `2026-12-31` |
| `TEXT`, `PERSON`, `PLACE` | null |

Unknown slot kinds from a newer SDK read as `TEXT` in an older Veya.

## Performing

`perform` runs on a background thread, with the slot values cut to 500 characters. Veya waits
**5 seconds**, connecting to your app included, and then offers to check what came of it. Checking
sends the same request `id` again: the SDK runs an id once and answers the repeat with the result,
as long as your process lives. To survive its death too, store the id with what you did.

| You return | The user hears |
| --- | --- |
| `ActionResult.done(text)` | "&lt;App&gt;: text", or "Done: &lt;name&gt; in &lt;App&gt;." when `text` is empty |
| `done(text, link = ...)` | the same, with a button that opens the link in your app |
| `done(text, undo = token)` | the same, with Undo, which calls `undo(token)` |
| `ActionResult.choose(question, options)` | your question and the options; see below |
| `ActionResult.failed(text)` | "&lt;App&gt; couldn't do that: text" |
| an `actionId` you no longer offer | that the app doesn't offer it any more |
| an exception | that the action failed; the SDK catches it so Veya always gets an answer |

`text` is at most 300 characters; keep it to one short sentence.

### Which one?

When several things fit, do nothing and ask:

```kotlin
ActionResult.choose(
    "Which Sam?",
    contacts.map { ActionOption(it.fullName, mapOf("contact" to it.id)) },
)
```

Veya shows up to 6 options and runs the action again with the slots the user has given so far plus
those of the option picked, so look for `request["contact"]` first.

### Asking first

Give anything that sends, pays, deletes or is otherwise hard to take back
`effect = ActionEffect.CONFIRM`. Veya then shows the action and every detail, and calls you only
after the user agrees; changing a detail asks again. The SDK refuses such an action when the
assistant didn't ask, and does not offer it to a Veya too old to ask (protocol 4 and earlier).

## Testing

`FakeVeya` in `assistant-sdk-testing` stands in for Veya in a unit test:

```kotlin
val veya = FakeVeya(actions = ShoppingList())
val said = veya.say("add oat milk to my shopping list") as Said.Ran
assertEquals("Added oat milk to your shopping list.", said.result.text)
veya.undo(said)
```

## What the user controls

Actions run only for apps the user turned on in Veya's Apps screen; actions are allowed by default
there and can be switched off per app. An app that does not trust the Veya installed (see
[context.md](context.md#trust)) offers Veya no actions at all.
