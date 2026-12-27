<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Veya binder protocol, version 5

This is the contract between Veya and the apps that use the SDK, as implemented by the AIDL files
in `sdk/src/main/aidl/org/prauga/assistant/sdk/protocol/` and the parcelables and constants in
`sdk/src/main/kotlin/org/prauga/assistant/sdk/protocol/`. Apps built against an SDK stay installed
long after Veya moves on, so both sides must keep talking to every older version.

## Stability promise

The protocol is **append-only**:

- A method keeps its name, parameters, return type, one-way flag and transaction code forever. New
  methods take the next free transaction code and are guarded by a new protocol version.
- A parcelable keeps the order and type of the fields it writes. New fields are appended at the end
  of its frame; readers that do not know them skip them.
- Constants (intent actions, permission name, status and result codes, slot kinds, sensitivity
  codes) never change value and are never reused.
- `Protocol.VERSION` only goes up.

`ProtocolCompatTest` pins all of the above, for every version up to 5. Changing one of the pinned
values is a breaking change and fails the build. [stability.md](stability.md) has the whole promise,
including the Kotlin API.

## Versions

| Version | Added |
| --- | --- |
| 1 | `IContextProvider`: `protocolVersion`, `requestSync`, `query`, `types`, `maxSensitivity`. `IAssistantRegistry`. |
| 2 (`VERSION_DESCRIBE`) | `IContextProvider.describe()`: types with labels, synonyms and flags. |
| 3 (`VERSION_ACTIONS`) | `IContextProvider.actions()` and `perform()`; `IActionCallback`. |
| 4 (`VERSION_SIGNALS`) | Signals: `IContextProvider.attachSignalSink()`, `ISignalSink`, `SignalParcel` and the signal broadcast. |
| 5 (`VERSION_REQUESTS`) | `IContextProvider.offers()`, `request()` and `trustsCaller()`; `IActionReplyCallback`, `ActionRequestParcel`, `ActionReplyParcel`; links; the effect and slot details of `ActionParcel`. |

Each side reports its version from `protocolVersion()` (transaction 0 on both interfaces). The
caller must not use a method newer than the version the other side reported: Veya asks a version 1
provider for `types()` instead of `describe()`, asks providers older than version 3 for no
actions, and gives providers older than version 4 no signal sink.

## Discovery and binding

| Name | Value |
| --- | --- |
| Provider intent action | `org.prauga.assistant.sdk.action.PROVIDER` |
| Registry intent action | `org.prauga.assistant.sdk.action.REGISTRY` |
| Bind permission | `org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER` |
| Signal broadcast action (since 4) | `org.prauga.assistant.sdk.action.SIGNAL` |
| Signal sender token action (since 4) | `org.prauga.assistant.sdk.action.SIGNAL_SENDER` |
| Assistant packages | `org.prauga.assistant`, `org.prauga.assistant.dev` |

- **App side.** The SDK's manifest declares the exported service
  `org.prauga.assistant.sdk.ContextProviderService` with an intent filter for the provider action,
  guarded by the bind permission. It also declares `<queries>` for the assistant packages.
- **Veya side.** Veya defines the bind permission with `signature` protection and holds it, so only
  Veya can bind a provider. It finds providers with `PackageManager.queryIntentServices` on the
  provider action, binds only those the user enabled, and drops idle connections. It exports
  `RegistryService` for the registry action, open to any app.
- **Signals (since 4).** Veya exports a broadcast receiver for the signal action and hands each
  version 4 provider it binds a signal sink; see [Signals](#signals).

## Caller verification

Inside the provider, every method except `protocolVersion()` first checks the calling UID
(`Binder.getCallingUid()`):

1. One of the UID's packages must be in `AssistantConfig.assistantPackages`, and
2. one of these must hold: the package is signed with the app's own key; `trustedSigners` is empty and
   the package is not the test build `org.prauga.assistant.dev`, or the app is debuggable; or the
   package's certificates are among `trustedSigners`, compared by SHA-256. With several signers, every
   one must be there; with a single signer and a rotation lineage (API 28+), any certificate in the
   lineage may be.

The bind permission, which Android checks before any of this, keeps every other app out. An
unverified caller gets empty answers: no items, no types, `SENSITIVITY_PUBLIC`, no actions, and
`ACTION_REFUSED` from `perform` and `request`.

On the registry, Veya checks that the calling UID owns the `packageName` it passes
(`RESULT_CALLER_MISMATCH` otherwise) and rate-limits each UID (`RESULT_RATE_LIMITED`).

## `IContextProvider` (implemented by the app, called by Veya)

Descriptor `org.prauga.assistant.sdk.protocol.IContextProvider`. Transaction codes are
`FIRST_CALL_TRANSACTION + n`.

| n | Method | One-way | Since |
| --- | --- | --- | --- |
| 0 | `int protocolVersion()` | no | 1 |
| 1 | `void requestSync()` | yes | 1 |
| 2 | `ContextItemParcel[] query(in ContextQueryParcel query)` | no | 1 |
| 3 | `String[] types()` | no | 1 |
| 4 | `int maxSensitivity()` | no | 1 |
| 5 | `ContextTypeParcel[] describe()` | no | 2 |
| 6 | `ActionParcel[] actions()` | no | 3 |
| 7 | `void perform(String actionId, in String[] slotNames, in String[] slotValues, IActionCallback callback)` | yes | 3 |
| 8 | `void attachSignalSink(ISignalSink sink)` | yes | 4 |
| 9 | `ActionParcel[] offers(int callerVersion)` | no | 5 |
| 10 | `void request(in ActionRequestParcel request, IActionReplyCallback callback)` | yes | 5 |
| 11 | `boolean trustsCaller()` | no | 5 |

- `protocolVersion()` returns `Protocol.VERSION` of the SDK the app was built with.
- `requestSync()` is a hint that Veya is about to ask; the SDK does nothing more than verify the
  caller. Veya does not call it today.
- `query()` returns at most `limit` items (clamped to 1..`MAX_ITEMS_PER_CALL`) matching the query,
  never above the app's `maxSensitivity()`, and stops at `MAX_ANSWER_CHARS` in all.
- `types()` returns the ids of at most `MAX_TYPES` types; `describe()` returns the same types with
  their vocabulary.
- `maxSensitivity()` returns the most sensitive kind of item the app will ever return.
- `actions()` returns at most `MAX_ACTIONS` actions.
- `perform()` runs one action. `slotNames[i]` pairs with `slotValues[i]`; unknown or null entries
  are skipped, values are cut at `MAX_SLOT_VALUE_CHARS`, and at most `MAX_SLOTS` are read. The app
  must call `callback.onResult` exactly once, whatever happens; the SDK guarantees this by catching
  every exception from the app's code.
- `offers()` returns the actions `callerVersion` can run. `actions()` and `offers()` for a caller
  older than version 5 leave out those with `EFFECT_CONFIRM`: that caller would not ask the user.
- `request()` runs an action, or takes one back when `undo` is set, and always answers once. The
  app refuses an `EFFECT_CONFIRM` action whose request is not `confirmed`. It runs one request `id`
  once and answers a repeat with the same reply, for the latest 32 ids of its process.
- `trustsCaller()` says whether the caller passed the checks above, so Veya can tell the user why an
  app shares nothing.
- `attachSignalSink()` gives the app a binder to push signals into (see [Signals](#signals)). The
  SDK keeps it only when the caller is verified, until Veya's process dies.

## `IActionCallback` (implemented by Veya)

Descriptor `org.prauga.assistant.sdk.protocol.IActionCallback`, one-way.

| n | Method |
| --- | --- |
| 0 | `void onResult(int status, String text)` |

`status` is one of `ACTION_DONE` (0), `ACTION_FAILED` (1), `ACTION_UNKNOWN` (2, no such action) or
`ACTION_REFUSED` (3, caller not verified or no action provider). `text` is a short sentence for the
user, at most `MAX_RESULT_CHARS`, possibly empty. Veya treats any other status as failed.

## `IActionReplyCallback` (implemented by Veya; since 5)

Descriptor `org.prauga.assistant.sdk.protocol.IActionReplyCallback`, one-way.

| n | Method |
| --- | --- |
| 0 | `void onReply(in ActionReplyParcel reply)` |

## `IAssistantRegistry` (implemented by Veya, called by apps)

Descriptor `org.prauga.assistant.sdk.protocol.IAssistantRegistry`.

| n | Method | One-way |
| --- | --- | --- |
| 0 | `int protocolVersion()` | no |
| 1 | `void donate(String packageName, in ContextItemParcel[] items, IResultCallback callback)` | yes |
| 2 | `void remove(String packageName, in String[] itemIds, IResultCallback callback)` | yes |
| 3 | `void removeAll(String packageName, IResultCallback callback)` | yes |
| 4 | `void notifyChanged(String packageName)` | yes |

- `donate()` hands Veya items to keep in its index; the callback gets the number stored or a
  negative result code. At most `MAX_ITEMS_PER_CALL` items per call; the app must be enabled.
- `remove()` and `removeAll()` drop donated items; the callback gets the number of ids passed, or
  0 for `removeAll`, or a negative result code.
- `notifyChanged()` tells Veya to drop what it cached from the app. `AssistantSDK.notifyChanged()`
  calls it on every assistant package. The SDK has no client helper for donations yet. Veya rate
  limits all registry calls from one UID together.

## `IResultCallback` (implemented by the app)

Descriptor `org.prauga.assistant.sdk.protocol.IResultCallback`, one-way.

| n | Method |
| --- | --- |
| 0 | `void onResult(int code)` |

Negative codes: `RESULT_NOT_ENABLED` (-1), `RESULT_CALLER_MISMATCH` (-2), `RESULT_TOO_MANY_ITEMS`
(-3), `RESULT_QUOTA_EXCEEDED` (-4), `RESULT_INVALID_ITEM` (-5), `RESULT_RATE_LIMITED` (-6).

## `ISignalSink` (implemented by Veya, called by apps; since 4)

Descriptor `org.prauga.assistant.sdk.protocol.ISignalSink`, one-way.

| n | Method |
| --- | --- |
| 0 | `void signal(in SignalParcel signal)` |

Each sink Veya hands out is tied to the package it gave it to; Veya also checks that the calling
UID owns that package.

## Signals

A signal is a small typed event an app pushes to Veya: "a new message from Sam", "a delivery
arrives today", "milk was added to the shopping list". Before version 4 Veya only pulled; signals
let it know what changed without asking every app.

### Design

Android limits how a background app may reach another app: it may not start a service in the
background, and Veya may not be running at all. A signal therefore takes one of two paths, and the
SDK picks the first that works:

1. **Binder, while connected.** When Veya binds a version 4 provider it calls
   `attachSignalSink()` with an `ISignalSink`. The SDK keeps the sink (only from a verified
   caller) and sends each signal with the one-way `ISignalSink.signal()`: no process start, no
   wait. The SDK drops the sink when Veya's process dies.
2. **Broadcast, otherwise.** The SDK sends an explicit broadcast (`setPackage`) with action
   `ACTION_SIGNAL` to each assistant package that passes the same check the SDK applies to
   incoming calls (see [Caller verification](#caller-verification)), so a signal never leaves the
   app for a Veya it does not trust. The broadcast requires the receiver to hold the bind permission, which
   only Veya, its definer with `signature` protection, holds. Explicit broadcasts reach manifest
   receivers on every Android version, so this wakes Veya when it is not running.

### Trust on Veya's side

Veya applies the trust model it uses for donations and actions to both paths:

- **Who sent it.** On the binder path, the sink's package plus `Binder.getCallingUid()`. On the
  broadcast path, `EXTRA_SENDER` must hold a `PendingIntent` the app created for
  `ACTION_SIGNAL_SENDER` (immutable, never sent); its creator UID and package, which Android sets
  and the sender cannot forge, name the sender. On Android 14 and later the SDK also shares its
  identity with the broadcast, and Veya rejects it when the sending UID differs from the token's
  creator. The receiver itself is exported without a permission, because a permission Veya defines
  is not granted to apps installed before Veya.
- **Only apps the user turned on.** A signal from an app that is not enabled in Veya's
  Integrations (`IntegrationGrants`) is dropped, as is one more sensitive than the user allowed.
- **Rate limit.** Veya takes `SIGNAL_BURST` (10) signals from one app at once and one more every
  `SIGNAL_REFILL_MILLIS` (6 s); the rest are dropped.
- **Checked fields.** Veya re-checks every field: empty or over-long type and item id drop the
  signal, the title is cut, a time in the future becomes now, and a signal older than Veya keeps
  signals is dropped. An unknown sensitivity is read as `SENSITIVITY_SENSITIVE`.

Neither path reports back: a signal is a hint, not a transaction. Veya keeps signals on the phone
only, for a bounded time and count, and shows a notification only when the app set `notify` and
the user turned notifications on for that app (off by default).

### The broadcast

| Extra | Type | Notes |
| --- | --- | --- |
| `org.prauga.assistant.sdk.extra.VERSION` | int | the sender's `Protocol.VERSION` |
| `org.prauga.assistant.sdk.extra.SENDER` | PendingIntent | the sender token |
| `org.prauga.assistant.sdk.extra.SIGNAL_TYPE` | String | as in `SignalParcel` |
| `org.prauga.assistant.sdk.extra.SIGNAL_ITEM_ID` | String | |
| `org.prauga.assistant.sdk.extra.SIGNAL_TIMESTAMP` | long | |
| `org.prauga.assistant.sdk.extra.SIGNAL_SENSITIVITY` | int | |
| `org.prauga.assistant.sdk.extra.SIGNAL_TITLE` | String, nullable | |
| `org.prauga.assistant.sdk.extra.SIGNAL_NOTIFY` | boolean | |
| `org.prauga.assistant.sdk.extra.SIGNAL_LINK` | String, nullable | since 5 |

The extras are plain values, never a parcelable of the SDK's, so Veya unparcels nothing an app
defines. New extras may be added; a reader ignores those it does not know.

## Parcelables

Every parcelable is written as a **frame**: an `int` byte length, then the fields. A reader reads
the fields it knows and then jumps to the end of the frame, so fields appended by a newer writer
are skipped by an older reader. A newer reader checks whether the frame has more data before
reading a field an older writer may not have written. A negative length, or one that runs past the
parcel, is rejected.

Strings are written with `writeString`, string arrays with `writeStringArray` (a null array reads
as empty).

### `ContextItemParcel`

| Field | Type | Notes |
| --- | --- | --- |
| `id` | String | at most `MAX_ID_CHARS` |
| `type` | String | a type id, at most `MAX_TYPE_CHARS` |
| `title` | String | at most `MAX_TITLE_CHARS` |
| `content` | String | at most `MAX_CONTENT_CHARS` |
| `timestamp` | long | epoch milliseconds |
| `expiresAt` | long | epoch milliseconds, or `NO_EXPIRY` (-1) |
| `sensitivity` | int | `SENSITIVITY_PUBLIC` (0), `SENSITIVITY_PERSONAL` (1), `SENSITIVITY_SENSITIVE` (2) |
| `metadataKeys` | String[] | at most `MAX_METADATA_ENTRIES`, each at most `MAX_METADATA_CHARS` |
| `metadataValues` | String[] | same length as `metadataKeys` |
| `link` | String, nullable | since 5; a URI, at most `MAX_LINK_CHARS`, opened with `ACTION_VIEW` in the app's package only |

A flag (see `ContextTypeParcel`) is set on an item when its metadata maps the flag's key to
`"true"`.

### `ContextQueryParcel`

| Field | Type | Notes |
| --- | --- | --- |
| `text` | String, nullable | words to match, or null for any |
| `types` | String[] | type ids; empty means any |
| `since` | long | epoch milliseconds, or `NO_SINCE` (`Long.MIN_VALUE`) |
| `limit` | int | clamped by the app to 1..`MAX_ITEMS_PER_CALL` |

### `ContextTypeParcel` (since 2)

| Field | Type | Notes |
| --- | --- | --- |
| `id` | String | at most `MAX_TYPE_CHARS` |
| `label` | String | at most `MAX_TITLE_CHARS` |
| `synonyms` | String[] | at most `MAX_SYNONYMS`, each at most `MAX_WORD_CHARS` |
| flag count | int | at most `MAX_FLAGS`; then, per flag: |
| flag key | String | a metadata key, at most `MAX_TYPE_CHARS` |
| flag synonyms | String[] | at most `MAX_SYNONYMS`, each at most `MAX_WORD_CHARS` |

### `ActionParcel` (since 3)

| Field | Type | Notes |
| --- | --- | --- |
| `id` | String | `[a-z][a-z0-9._-]*`, at most `MAX_ACTION_ID_CHARS` |
| `name` | String | at most `MAX_ACTION_NAME_CHARS` |
| `description` | String | one line, at most `MAX_DESCRIPTION_CHARS` |
| `slotNames` | String[] | `[a-z][a-z0-9]*`, at most `MAX_SLOT_NAME_CHARS`, at most `MAX_SLOTS` |
| `slotKinds` | String[] | same length; `text`, `number`, `duration`, `time`, `date`, `person` or `place` |
| `examples` | String[] | `MIN_EXAMPLES` to `MAX_EXAMPLES`, each at most `MAX_EXAMPLE_CHARS`, no `|` or line break, `{slot}` placeholders naming declared slots at most once each |
| `effect` | int | since 5; `EFFECT_READS` (0), `EFFECT_CHANGES` (1), `EFFECT_CONFIRM` (2). Missing reads as 1, an unknown value as 2 |
| slot count | int | since 5; then, per slot, in order: |
| required | int | 1 when Veya should ask for it |
| question | String, nullable | at most `MAX_QUESTION_CHARS` |
| choices | String[] | at most `MAX_SLOT_CHOICES`, each at most `MAX_CHOICE_CHARS` |

Veya re-checks every field it receives and ignores an action that breaks these rules instead of
failing the whole list. An unknown slot kind should be read as `text`.

### `ActionRequestParcel` (since 5)

| Field | Type | Notes |
| --- | --- | --- |
| `id` | String | the same for a repeat of the same request |
| `actionId` | String | |
| `slotNames` | String[] | declared slots, and those of an option the user picked |
| `slotTexts` | String[] | what the user said, same length |
| `slotValues` | String[] | what Veya read by the slot's kind, empty when nothing: a decimal number, seconds, `HH:mm` or `yyyy-MM-ddTHH:mm`, `yyyy-MM-dd` |
| `confirmed` | int | 1 when the user agreed to this very request |
| `undo` | String, nullable | the token of the reply to take back |

### `ActionReplyParcel` (since 5)

| Field | Type | Notes |
| --- | --- | --- |
| `status` | int | an action status, or `ACTION_CHOOSE` (4): nothing was done, `text` is a question |
| `text` | String | at most `MAX_RESULT_CHARS` |
| `link` | String, nullable | where to see the result |
| `undo` | String, nullable | a token that takes it back, at most `MAX_TOKEN_CHARS` |
| option count | int | at most `MAX_OPTIONS`; then, per option: |
| label | String | at most `MAX_CHOICE_CHARS` |
| slot names, slot texts | String[], String[] | added to the request when the user picks it |

### `SignalParcel` (since 4)

| Field | Type | Notes |
| --- | --- | --- |
| `type` | String | the id of the type of item it is about, at most `MAX_TYPE_CHARS` |
| `itemId` | String | at most `MAX_ID_CHARS`; a newer signal for the same type and id replaces the older |
| `timestamp` | long | epoch milliseconds |
| `sensitivity` | int | a sensitivity code |
| `title` | String, nullable | one line for the user, at most `MAX_SIGNAL_TITLE_CHARS` |
| `notify` | int | 1 when the app thinks the user should be told now, else 0 |
| `link` | String, nullable | since 5; as in `ContextItemParcel` |

## Limits

| Constant | Value |
| --- | --- |
| `MAX_ITEMS_PER_CALL` | 500 |
| `MAX_ID_CHARS` | 128 |
| `MAX_TYPE_CHARS` | 64 |
| `MAX_TITLE_CHARS` | 200 |
| `MAX_CONTENT_CHARS` | 2000 |
| `MAX_METADATA_ENTRIES` | 16 |
| `MAX_METADATA_CHARS` | 200 |
| `MAX_TYPES` | 32 |
| `MAX_SYNONYMS` | 16 |
| `MAX_FLAGS` | 8 |
| `MAX_WORD_CHARS` | 40 |
| `MAX_ACTIONS` | 32 |
| `MAX_ACTION_ID_CHARS` | 64 |
| `MAX_ACTION_NAME_CHARS` | 60 |
| `MAX_DESCRIPTION_CHARS` | 200 |
| `MAX_SLOTS` | 8 |
| `MAX_SLOT_NAME_CHARS` | 32 |
| `MIN_EXAMPLES` / `MAX_EXAMPLES` | 3 / 10 |
| `MAX_EXAMPLE_CHARS` | 120 |
| `MAX_SLOT_VALUE_CHARS` | 500 |
| `MAX_RESULT_CHARS` | 300 |
| `MAX_SIGNAL_TITLE_CHARS` | 120 |
| `SIGNAL_BURST` / `SIGNAL_REFILL_MILLIS` | 10 / 6000 |
| `MAX_LINK_CHARS` | 500 |
| `MAX_QUESTION_CHARS` | 120 |
| `MAX_SLOT_CHOICES` / `MAX_CHOICE_CHARS` | 12 / 60 |
| `MAX_OPTIONS` | 6 |
| `MAX_TOKEN_CHARS` | 200 |
| `MAX_ANSWER_CHARS` | 200000 |

Limits may be raised in a later version but a receiver must keep accepting, and cutting to, the
values above when talking to an older peer.
