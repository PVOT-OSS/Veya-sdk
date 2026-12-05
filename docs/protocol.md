<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Veya binder protocol, version 3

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

`ProtocolCompatTest` pins all of the above for version 3. Changing one of the pinned values is a
breaking change and fails the build.

## Versions

| Version | Added |
| --- | --- |
| 1 | `IContextProvider`: `protocolVersion`, `requestSync`, `query`, `types`, `maxSensitivity`. `IAssistantRegistry`. |
| 2 (`VERSION_DESCRIBE`) | `IContextProvider.describe()`: types with labels, synonyms and flags. |
| 3 (`VERSION_ACTIONS`) | `IContextProvider.actions()` and `perform()`; `IActionCallback`. |

Each side reports its version from `protocolVersion()` (transaction 0 on both interfaces). The
caller must not use a method newer than the version the other side reported: Veya asks a version 1
provider for `types()` instead of `describe()`, and asks providers older than version 3 for no
actions.

## Discovery and binding

| Name | Value |
| --- | --- |
| Provider intent action | `org.prauga.assistant.sdk.action.PROVIDER` |
| Registry intent action | `org.prauga.assistant.sdk.action.REGISTRY` |
| Bind permission | `org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER` |
| Assistant packages | `org.prauga.assistant`, `org.prauga.assistant.dev` |

- **App side.** The SDK's manifest declares the exported service
  `org.prauga.assistant.sdk.ContextProviderService` with an intent filter for the provider action,
  guarded by the bind permission. It also declares `<queries>` for the assistant packages.
- **Veya side.** Veya defines the bind permission with `signature` protection and holds it, so only
  Veya can bind a provider. It finds providers with `PackageManager.queryIntentServices` on the
  provider action, binds only those the user enabled, and drops idle connections. It exports
  `RegistryService` for the registry action, open to any app.

## Caller verification

Inside the provider, every method except `protocolVersion()` first checks the calling UID
(`Binder.getCallingUid()`):

1. One of the UID's packages must be in `AssistantConfig.assistantPackages`, and
2. that package's signing certificates must be pinned: the SHA-256 of each certificate is compared
   with `OfficialSigners.SHA256` plus `AssistantConfig.additionalTrustedSigners`. With several
   signers, every one must be pinned; with a single signer and a rotation lineage (API 28+), any
   certificate in the lineage may be.

An unverified caller gets empty answers: no items, no types, `SENSITIVITY_PUBLIC`, no actions, and
`ACTION_REFUSED` from `perform`. Version 3 ships with no official signer; apps pin Veya's
certificate through `additionalTrustedSigners`.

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

- `protocolVersion()` returns `Protocol.VERSION` of the SDK the app was built with.
- `requestSync()` is a hint that Veya is about to ask; the SDK does nothing more than verify the
  caller.
- `query()` returns at most `limit` items (clamped to 1..`MAX_ITEMS_PER_CALL`) matching the query,
  never above the app's `maxSensitivity()`.
- `types()` returns the ids of at most `MAX_TYPES` types; `describe()` returns the same types with
  their vocabulary.
- `maxSensitivity()` returns the most sensitive kind of item the app will ever return.
- `actions()` returns at most `MAX_ACTIONS` actions.
- `perform()` runs one action. `slotNames[i]` pairs with `slotValues[i]`; unknown or null entries
  are skipped, values are cut at `MAX_SLOT_VALUE_CHARS`, and at most `MAX_SLOTS` are read. The app
  must call `callback.onResult` exactly once, whatever happens; the SDK guarantees this by catching
  every exception from the app's code.

## `IActionCallback` (implemented by Veya)

Descriptor `org.prauga.assistant.sdk.protocol.IActionCallback`, one-way.

| n | Method |
| --- | --- |
| 0 | `void onResult(int status, String text)` |

`status` is one of `ACTION_DONE` (0), `ACTION_FAILED` (1), `ACTION_UNKNOWN` (2, no such action) or
`ACTION_REFUSED` (3, caller not verified or no action provider). `text` is a short sentence for the
user, at most `MAX_RESULT_CHARS`, possibly empty. Veya treats any other status as failed.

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
  calls it on every assistant package. The SDK has no client helper for donations in 0.3.0.

## `IResultCallback` (implemented by the app)

Descriptor `org.prauga.assistant.sdk.protocol.IResultCallback`, one-way.

| n | Method |
| --- | --- |
| 0 | `void onResult(int code)` |

Negative codes: `RESULT_NOT_ENABLED` (-1), `RESULT_CALLER_MISMATCH` (-2), `RESULT_TOO_MANY_ITEMS`
(-3), `RESULT_QUOTA_EXCEEDED` (-4), `RESULT_INVALID_ITEM` (-5), `RESULT_RATE_LIMITED` (-6).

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

Veya re-checks every field it receives and ignores an action that breaks these rules instead of
failing the whole list. An unknown slot kind should be read as `text`.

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

Limits may be raised in a later version but a receiver must keep accepting, and cutting to, the
values above when talking to an older peer.
