<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Sharing context

A `ContextProvider` lets Veya answer from your app's data: "what's on my shopping list", "search my
notes for the wifi password", "summarize my groceries". Veya asks; your app answers from the phone,
and nothing leaves it.

```kotlin
class ShoppingList : ContextProvider {
    override val types = listOf(ContextType(id = "shopping_item", label = "Shopping list"))

    override val maxSensitivity = Sensitivity.PERSONAL

    override suspend fun query(query: ContextQuery): List<ContextItem> = ...
}

AssistantSDK.registerContextProvider(ShoppingList())
```

Register one provider, in `Application.onCreate`, so it is there when Veya binds your app in the
background. Registering again replaces it.

## When Veya asks

Veya calls `query` only for apps the user turned on, and only when a request needs your data:

| Request | `text` | `types` | `limit` |
| --- | --- | --- | --- |
| Your words: "what's on my groceries" | the subject after a link word such as "named" or "from", else null | the ids of your types whose words matched | 5 |
| "Summarize my groceries" | as above | as above | 20 |
| "Reply to Sam", for types whose words read as messages | `"Sam"` | those types | 30 |
| Search across apps | the whole search text | empty (any) | 10 |

`since` is null today; signals are how Veya learns what is recent. The vocabulary that routes a
request to you is described in [vocabulary.md](vocabulary.md).

## Answering

- **Be fast.** `query` runs on a background thread, and Veya moves on without you after **300 ms**.
  Answer from memory or a local index; never from the network.
- **Use `text` to rank, not only to filter.** Return items that match first. Veya ranks your items
  again (words in the title count most, then the content, then the newest), and an empty answer
  to "what's on my shopping list" reads as "nothing".
- **Respect `types`, `since` and `limit`.** Veya drops items of other types, items older than
  `since` and anything past 20 items, so sending them only costs time.
- `requestSync()` exists in the protocol, but Veya does not call it; there is nothing to do.

## Items

| Field | What Veya does with it |
| --- | --- |
| `id` | Identifies the item; signals about it use the same id. |
| `type` | Must be one of your `ContextType` ids to match a request for that type. |
| `title` | The line the user sees, cut to 200 characters. |
| `content` | Shown after the title and used for summaries, cut to 2000 characters. |
| `timestamp` | Shown as the item's age ("2 h ago") and used to rank. |
| `sensitivity` | Items above what the user allowed are dropped. |
| `expiresAt` | Items at or past it are dropped. |
| `link` | A URI that opens the item in your app. Veya offers it under the answer and opens it in your app only; an exported activity has to take it. |
| `metadata` | Never shown. A key mapped to `"true"` sets the flag with that key; up to 16 entries. |

A reply looks like this:

```
Here's what I found:
• Milk (Shopping list sample, 2 h ago)
• Eggs (Shopping list sample, 5 min ago)
```

## Sensitivity

Every item has a `Sensitivity`: `PUBLIC`, `PERSONAL` or `SENSITIVE`. Two ceilings apply:

1. `maxSensitivity`, your own promise. The SDK drops anything above it before it leaves your app.
2. The user's choice for your app in Veya's Apps screen. Turning your app on allows up to
   `PERSONAL`; the user can lower or raise it there.

Veya keeps only what is at or below both.

## Keeping Veya up to date

Veya caches each answer for about 30 seconds. When your data changes, call
`AssistantSDK.notifyChanged(context)` so the next request asks again. Veya rate limits these
calls, so send one per batch of changes, not one per row.

## Trust

Nothing to set up: Veya finds every app with the SDK, and connects to yours once the user turns it
on. Your provider service answers only a caller that

- holds the permission `org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER`, which Veya defines
  and Android gives only to apps signed with Veya's key; and
- is Veya's package, `org.prauga.assistant`. Its test build, `org.prauga.assistant.dev`, is answered
  only by debuggable apps and by apps signed with the same key.

That leaves an app someone installed under Veya's own name instead of Veya. If your data calls for
ruling that out too, name the signing certificates you accept, and only a Veya signed with one of
them is answered:

```kotlin
AssistantSDK.configure(AssistantConfig(trustedSigners = setOf(VEYA_SHA256)))
```

Get the digest of a Veya build with `apksigner verify --print-certs veya.apk`. Remember that builds
from different stores can be signed with different keys. A malformed digest throws when the
`AssistantConfig` is made.

A Veya you don't trust still lists your app, but gets no items, no words and no actions;
`AssistantSDK.status(context)` is then `NOT_TRUSTED`.
