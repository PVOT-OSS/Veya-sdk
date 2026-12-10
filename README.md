<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Veya SDK

The Veya SDK lets an Android app work with [Veya](https://github.com/PVOT-OSS/Veya), an assistant
that runs entirely on the phone. With it your app can:

- **share context**: answer questions such as "what's on my shopping list" from your own data;
- **teach words**: tell Veya what people call your data ("groceries", "things to buy") and which
  flags they use ("bought"), so those words reach your app without Veya knowing about it in advance;
- **offer actions**: let the user say "add milk to my shopping list" and have your app do it;
- **send signals**: tell Veya the moment something happens ("a new message from Sam", "a delivery
  arrives today"), so "what's new" knows without asking every app.

Everything stays on the device. The SDK talks to Veya over Android binder; it needs no
`INTERNET` permission and adds none. Veya only calls apps the user has turned on in its
Integrations screen, and only up to the most sensitive kind of data the user allowed.

The SDK is licensed under the [Apache License 2.0](LICENSES/Apache-2.0.txt), so any app, open or
closed, can use it. Veya itself is AGPL-3.0-or-later.

| | |
| --- | --- |
| Coordinates | `org.prauga.assistant:assistant-sdk:0.4.0` |
| Min SDK | 23 |
| Protocol | version 4 ([docs/protocol.md](docs/protocol.md)) |

## Add Veya in 10 minutes

### 1. Add the dependency

The SDK is not on a public repository yet. Publish it to your local Maven repository:

```sh
git clone https://github.com/PVOT-OSS/Veya-sdk
cd Veya-sdk
./gradlew :sdk:publishToMavenLocal
```

then add `mavenLocal()` to your repositories and the dependency to your app module:

```kotlin
dependencies { implementation("org.prauga.assistant:assistant-sdk:0.4.0") }
```

Alternatively, include this repository as a composite build (`includeBuild("../Veya-sdk")` in
`settings.gradle.kts`) and substitute `org.prauga.assistant:assistant-sdk` with `project(":sdk")`.

There is no manifest change to make. The SDK's manifest merges in the service Veya binds to
(`org.prauga.assistant.sdk.ContextProviderService`) and the `<queries>` entries it needs to reach
Veya on Android 11 and later.

### 2. Describe your data and its words

Implement `ContextProvider`. `types` is your vocabulary: each `ContextType` has a stable `id`, a
`label`, the `synonyms` people use for it, and optional `flags` (a metadata key and the words for
it). An item counts as flagged when its metadata holds the flag's key with the value `"true"`.

```kotlin
class ShoppingList : ContextProvider {
    override val types =
        listOf(
            ContextType(
                id = "shopping_item",
                label = "Shopping list",
                synonyms = listOf("shopping list", "groceries", "things to buy"),
                flags = listOf(ContextFlag("bought", listOf("bought", "picked up"))),
            )
        )

    override val maxSensitivity = Sensitivity.PERSONAL

    override fun query(query: ContextQuery): List<ContextItem> =
        items(matching = query.text, since = query.since).take(query.limit).map {
            ContextItem(
                id = it.id,
                type = "shopping_item",
                title = it.name,
                timestamp = it.added,
                sensitivity = Sensitivity.PERSONAL,
                metadata = mapOf("bought" to it.bought.toString()),
            )
        }
}
```

`query` runs on a binder thread. Items more sensitive than `maxSensitivity` are dropped before they
leave your app, and Veya drops anything above what the user allowed for your app.

### 3. Declare actions

Implement `ActionProvider`. Each `AssistantAction` has a stable `id`, a `name` shown to the user, a
one-line `description`, typed `slots`, and 3 to 10 `examples` written the way a user would say
them, with `{slot}` where a slot's value goes. The constructor checks all of this, so a mistake
fails when your app starts, not when the user asks.

```kotlin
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
```

`perform` runs on a background thread; answer within a few seconds. The text you return is shown to
the user (at most 300 characters). If `perform` throws, Veya is told the action failed.

### 4. Register at startup

```kotlin
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AssistantSDK.configure(AssistantConfig(additionalTrustedSigners = setOf(VEYA_SHA256)))
        val list = ShoppingList()
        AssistantSDK.registerContextProvider(list)
        AssistantSDK.registerActionProvider(list)
    }
}
```

When your data changes, call `AssistantSDK.notifyChanged(context)` so Veya drops what it cached.

### 5. Send signals

When something happens that the user may want to hear about, send a signal. It is small: the
type and id of the item it is about, when it happened, how sensitive it is, an optional one-line
title, and whether it is worth telling the user now.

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

`signal` returns at once and may be called from any thread, even while your app is in the
background. While Veya is connected the signal goes over binder; otherwise the SDK sends it as a
broadcast that wakes Veya, but only to a Veya signed with a pinned key. Veya keeps signals only
from apps the user turned on, drops those more sensitive than allowed, and takes 10 at once and
then one every 6 seconds from each app. With `notify = true` Veya may show a quiet notification,
only if the user turned notifications on for your app; they are off by default. The user hears
about the rest when they ask "what's new" or "anything new from <your app>".

**Trusting Veya.** The SDK answers only a caller whose package is one of
`AssistantConfig.assistantPackages` (`org.prauga.assistant` and `org.prauga.assistant.dev` by
default) *and* whose signing certificate's SHA-256 is pinned. This release ships no built-in
signer, so pass the SHA-256 of the Veya build you use in `additionalTrustedSigners` (for an
installed APK: `apksigner verify --print-certs veya.apk`). Until you do, Veya sees your app but
gets no data and no actions from it.

### How Veya finds your app

1. Veya lists the services that handle the `org.prauga.assistant.sdk.action.PROVIDER` intent. The
   SDK's merged manifest declares that service for you, so installing your app is enough to make
   it show up in Veya's Integrations screen.
2. Nothing is read until the user turns your app on there and picks the most sensitive kind of
   data it may share.
3. Veya then binds the service. Only Veya can: the service requires
   `org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER`, a signature permission Veya defines.
   On every call the SDK also checks the caller's package and signing certificate as above.
4. Veya reads your protocol version, your vocabulary and your actions, and asks for items or runs
   an action when a request needs them. Idle connections are dropped after a while.

The [`sample`](sample/) app is a complete, minimal integration: a shopping list with vocabulary,
one action, and a signal each time an item is added. Build it with `./gradlew :sample:assembleDebug -PveyaSignerSha256=<digest>`.
To add an item without Veya asking, and so try the broadcast path of signals, run
`adb shell am start -n org.prauga.assistant.sample/.AddItemActivity --es item eggs`.

## Building

Requirements: JDK 21 and the Android SDK (set `sdk.dir` in `local.properties` or `ANDROID_HOME`).

```sh
./gradlew :sdk:assembleRelease :sdk:testDebugUnitTest :sdk:apiCheck :sdk:publishToMavenLocal :sample:assembleDebug
```

`apiCheck` compares the public Kotlin API with `sdk/api/sdk.api` and fails on any difference. When
a change to the API is intended and allowed by [docs/stability.md](docs/stability.md), run
`./gradlew :sdk:apiDump` and commit the new dump with it.

`ProtocolCompatTest` pins the protocol version, the AIDL methods, their transaction codes and their
one-way flags. If it fails, the change would break apps already installed; see
[docs/protocol.md](docs/protocol.md) for how to evolve the protocol instead.

## Licence

Apache License 2.0. The project follows [REUSE](https://reuse.software/); `reuse lint` checks it.
