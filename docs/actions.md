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

    override fun perform(actionId: String, slots: Map<String, String>): ActionResult {
        val item = slots["item"] ?: return ActionResult.failed("Say what to add.")
        add(item)
        return ActionResult.done("Added $item to your shopping list.")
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
| `examples` | 3 to 10 requests, each at most 120 characters, with no `|` or line break. `{slot}` marks where a slot's value goes; each slot at most once per example, and each example needs words besides its slots. |

The constructors check all of this, so a mistake throws when your app starts instead of failing
when the user asks. Up to 32 actions are offered.

## How Veya matches a request

Veya reads your actions each time it binds your app. Today it matches a request against your
examples as patterns: the words must match an example, and each `{slot}` takes the words in its
place, with the user's capitals ("add Oat milk to my shopping list" gives `item = "Oat milk"`).
Write examples the way people talk, and cover the common phrasings: they are all Veya has.

Veya's own features win when both fit, so "set an alarm" stays Veya's. If a slot is missing, Veya
asks for it ("Add to shopping list: which item?"). `SlotKind` tells Veya what a slot holds; today
the value reaches you as the words the user said, so parse numbers, dates and times yourself.

Unknown slot kinds from a newer SDK read as `TEXT` in an older Veya.

## Performing

`perform` runs on a background thread, with the slot values cut to 500 characters. Veya waits
**5 seconds**, connecting to your app included, and then tells the user your app did not answer.
There is no confirmation step, so offer only actions that are safe to run on a request or easy to
undo.

| You return | The user hears |
| --- | --- |
| `ActionResult.done(text)` | "&lt;App&gt;: text", or "Done: &lt;name&gt; in &lt;App&gt;." when `text` is empty |
| `ActionResult.failed(text)` | "&lt;App&gt; couldn't do that: text" |
| an `actionId` you no longer offer | that the app doesn't offer it any more |
| an exception | that the action failed; the SDK catches it so Veya always gets an answer |

`text` is at most 300 characters; keep it to one short sentence.

## What the user controls

Actions run only for apps the user turned on in Veya's Apps screen; actions are allowed by default
there and can be switched off per app. An app whose SDK has not pinned Veya's signer (see
[context.md](context.md#trust)) offers Veya no actions at all.
