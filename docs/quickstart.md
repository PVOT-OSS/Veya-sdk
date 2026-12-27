<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Add Veya to your app in 10 minutes

By the end, a user can ask Veya "what's on my shopping list", "add milk to my shopping list" and
"what's new", and your app answers. The [`sample`](../sample/) app is this page as code.

## 1. Add the dependency (1 minute)

Add the SDK's repository in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        maven("https://pvot-oss.github.io/Veya-sdk/maven") {
            content { includeGroup("org.prauga.assistant") }
        }
    }
}
```

and the dependency in your app:

```kotlin
dependencies { implementation("org.prauga.assistant:assistant-sdk:1.0.0") }
```

Or include the repository as a composite build: `includeBuild("../Veya-sdk")` in
`settings.gradle.kts`, substituting `org.prauga.assistant:assistant-sdk` with `project(":sdk")`.

For tests, add `testImplementation("org.prauga.assistant:assistant-sdk-testing:1.0.0")`.

There is no manifest change, no permission and no `INTERNET`: the SDK's manifest merges in the
service Veya binds to and the `<queries>` your app needs to see Veya. Min SDK is 23.

## 2. Pin Veya (1 minute)

The SDK talks only to a Veya whose signing certificate you trust. A Veya signed with the same key
as your app needs nothing here. For any other, get its SHA-256 from the Veya APK you use:

```sh
apksigner verify --print-certs veya.apk | grep SHA-256
```

## 3. Share your data and its words (3 minutes)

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

    override suspend fun query(query: ContextQuery): List<ContextItem> {
        val since = query.since ?: Long.MIN_VALUE
        val text = query.text
        return entries
            .filter { it.added >= since }
            .sortedByDescending { text != null && it.name.contains(text, ignoreCase = true) }
            .take(query.limit)
            .map {
                ContextItem(
                    id = it.id,
                    type = "shopping_item",
                    title = it.name,
                    timestamp = it.added,
                    sensitivity = Sensitivity.PERSONAL,
                    metadata = mapOf("bought" to it.bought.toString()),
                    link = "myapp://item/${it.id}",
                )
            }
    }
}
```

`query` must answer within 300 ms, from memory or a local index. `link` lets the user open the item
from the answer; an exported activity of yours has to take it.
[context.md](context.md) and [vocabulary.md](vocabulary.md) explain every field.

## 4. Offer an action (2 minutes)

Make the same class an `ActionProvider`:

```kotlin
override val actions =
    listOf(
        AssistantAction(
            id = "shopping.add",
            name = "Add to shopping list",
            description = "Adds one item to the shopping list.",
            slots = listOf(ActionSlot("item", question = "What should I add?")),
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

override suspend fun undo(token: String): ActionResult {
    remove(token)
    return ActionResult.done("Took it off again.")
}
```

The examples are how Veya recognises the request, so write them as people talk. Give an action that
sends, pays or deletes `effect = ActionEffect.CONFIRM`, and Veya asks before it runs. See
[actions.md](actions.md).

## 5. Register at startup (1 minute)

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

Registering in `Application.onCreate` matters: Veya binds your app in the background, without
opening any screen.

The same in the short form, without implementing the interfaces:

```kotlin
AssistantSDK.register {
    type("shopping_item", "Shopping list", "groceries", "things to buy")
    items { query -> list.find(query) }
    action("shopping.add", "Add to shopping list") {
        slot("item", question = "What should I add?")
        example("add {item} to my shopping list", "buy {item}", "I need {item}")
        perform { ActionResult.done("Added ${list.add(it["item"])}.") }
    }
}
```

## 6. Send signals and change notices (1 minute)

When something happens the user may want to hear about, send a signal; when your data changes,
tell Veya to drop its cache:

```kotlin
fun add(name: String) {
    val entry = Entry(UUID.randomUUID().toString(), name, System.currentTimeMillis())
    entries += entry
    AssistantSDK.notifyChanged(context)
    AssistantSDK.signal(
        context,
        AssistantSignal(
            type = "shopping_item",
            itemId = entry.id,
            title = "Added $name to the shopping list",
            notify = true,
        ),
    )
}
```

See [signals.md](signals.md) for limits and what Veya does with them.

## 7. Try it (1 minute)

1. Install Veya and your app. Your app appears in Veya's Apps screen as soon as it is installed.
2. Open it there and turn it on. That allows items up to `PERSONAL`; the user can change it.
3. Ask Veya "what's on my shopping list", "add milk to my shopping list", then "what's new".

## When nothing happens

- **Your app is listed but Veya finds nothing.** Your app doesn't trust the Veya you installed.
  Logcat, tag `VeyaSDK`, shows the digest to pin; `AssistantSDK.status(context)` says
  `NOT_TRUSTED`, and Veya says so on your app's page.
- **"What's on my …" is not understood.** The request has to use one of your synonyms as a whole
  phrase; add the words people really say. Veya re-reads them when it next connects to your app.
- **An item is missing.** It is above the sensitivity the user allowed, past its `expiresAt`, or
  `query` took longer than 300 ms.
- **The action is not understood.** Add an example phrased the way you asked.

Before you ship, read [stability.md](stability.md) for what the SDK promises to keep working.
