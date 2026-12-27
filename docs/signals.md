<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Signals

A signal tells Veya the moment something happens in your app: "a new message from Sam", "a delivery
arrives today", "milk was added to the shopping list". Veya keeps it for "what's new" and may show
a quiet notification, without asking every app.

```kotlin
AssistantSDK.signal(
    context,
    AssistantSignal(
        type = "shopping_item",
        itemId = item.id,
        title = "Added ${item.name} to the shopping list",
        sensitivity = Sensitivity.PERSONAL,
        notify = true,
    ),
)
```

## Fields

| Field | Use |
| --- | --- |
| `type` | The id of one of your `ContextType`s, so the signal lines up with the items you share. |
| `itemId` | The item's id, as `query` reports it. A newer signal with the same type and id replaces the older one. |
| `title` | The line the user sees, cut to 120 characters, line breaks made spaces. Without one Veya says "Something new". |
| `timestamp` | When it happened; defaults to now. A time in the future becomes now; older than 7 days is dropped. |
| `sensitivity` | Dropped when above what the user allowed for your app. |
| `notify` | Whether it is worth telling the user now. |
| `link` | A URI that opens it in your app, from "what's new" or the notification. |

The constructor throws on an empty or too long `type` or `itemId`.

## Sending

`signal` returns at once and may be called from any thread, even while your app is in the
background. It returns false when no trusted Veya could be given the signal, for example before
you pinned Veya's signer.

The SDK picks the first path that works:

1. **Binder**, while Veya is connected to your app: a one-way call, no process start.
2. **Broadcast** otherwise: an explicit broadcast that wakes Veya, sent only to a Veya signed with a
   key you pinned, and readable only by a holder of Veya's signature permission. It carries a token
   that proves your app sent it.

Neither path reports back: a signal is a hint, not a transaction.

## What Veya does with it

- **Only from apps the user turned on**, and only up to the sensitivity they allowed.
- **Rate limit:** 10 at once from one app, then one every 6 seconds; the rest are dropped. Send what
  a person would want to hear about, not every change. Use `notifyChanged` for the rest.
- **Kept on the phone** for 7 days: at most 50 per app and 500 in all, the oldest dropped first.
  Turning your app off or uninstalling it forgets its signals.
- **"What's new"** and **"anything new from &lt;app&gt;"** list the last 24 hours, newest first, up to 8:
  "• Added milk to the shopping list (Shopping list sample, 5 min ago)". "Anything new from Sam"
  also finds signals whose title names Sam.
- **Notifications:** with `notify = true` Veya shows a silent, low-importance notification, but
  only when the user turned notifications on for your app; they are off by default. One
  notification per type and item id, replaced by a newer signal. For `SENSITIVE` signals the lock
  screen shows only "Something new". Tapping it opens the `link`, or your app without one.

## Trying it

The sample adds an item, and so sends a signal, without Veya asking:

```sh
adb shell am start -n org.prauga.assistant.sample/.AddItemActivity --es item eggs
```

With Veya not connected to the sample, this goes over the broadcast path. Then ask Veya "what's
new".
