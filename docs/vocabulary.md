<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Vocabulary

Veya knows nothing about your app in advance. Your `ContextProvider.types` tell it what people call
your data, so "what's on my groceries" reaches a shopping list app without a Veya update.

```kotlin
override val types =
    listOf(
        ContextType(
            id = "shopping_item",
            label = "Shopping list",
            synonyms = listOf("shopping list", "groceries", "things to buy"),
            flags = listOf(ContextFlag("bought", listOf("bought", "picked up"))),
        )
    )
```

## Types

| Field | Use |
| --- | --- |
| `id` | Stable across versions, at most 64 characters. Items and signals name it. It also counts as one of the type's words. |
| `label` | What the user sees for this kind of item in Veya's screens. It is not matched against requests; put the same words in `synonyms`. |
| `synonyms` | The phrases people say: up to 16, each at most 40 characters. |
| `flags` | Yes-or-no properties people ask about: up to 8. |

Veya reads your types each time it binds your app and keeps them until the next bind, so a change
takes effect the next time Veya connects to your app. Only apps the user turned on add words.

## How requests match

Veya lowercases a request and matches your synonyms as whole phrases, longest first. There is no
stemming: list "grocery" and "groceries" if people say both. The whole request has to fit one of
these shapes:

- lead-in words such as "show me", "what's on", "do I have any", "my", then `<type>`: "what's on
  my groceries", "show my things to buy";
- a flag before the type: "bought groceries";
- a subject after a link word ("from", "by", "with", "about", "for", "named", "called",
  "mentioning", "containing", "on", "of"): "groceries named milk". The subject becomes
  `ContextQuery.text`;
- `search my <type> for <subject>`;
- any of these followed by `in <app>` to pick one app when several share a word.

When the words match types in several apps, Veya asks each of them and merges the answers.

## Flags

A flag is set on an item when its `metadata` maps the flag's `key` to `"true"`:

```kotlin
ContextItem(..., metadata = mapOf("bought" to entry.bought.toString()))
```

"bought groceries" then keeps only bought items, and the reply marks them ("• Milk, bought").
There is no negation: to ask for items without a property, declare a flag for that too, such as
`ContextFlag("to_buy", listOf("still to buy", "unbought"))`, and set it on the items not bought.

## Words that work well

- Use the words your users use, as they say them: "things to buy", not "purchase items".
- Several short phrases match more requests than one long one.
- If your items are messages, include "messages" or "texts" in the type's synonyms: Veya then
  also answers "reply to Sam" and "what did Sam say" from them, and a bare flag ("unread") works
  as a request.
