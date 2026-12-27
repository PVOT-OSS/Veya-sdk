<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Changelog

## 0.5.0

Protocol version 4, unchanged. The first release on a public Maven repository, and groundwork for
1.0.

### Changed

- `ContextProviderService` is internal. Apps never used it directly; its class name, which an app
  may name in its manifest, stays the same.
- `AssistantConfig` checks each `additionalTrustedSigners` digest when it is made, instead of
  failing later on a binder thread or in `signal`.

### Added

- A stability promise for the protocol and the Kotlin API (docs/stability.md), enforced by
  explicit API mode and a committed API dump (`sdk/api/sdk.api`) that `apiCheck` compares with
  every build.
- A ten-minute guide and reference pages for context, vocabulary, actions and signals, written
  against what Veya does today, and KDoc for every public type.
- The sample marks items bought, so its "bought" flag has items to find.
- Release builds publish a Javadoc jar, sign with a key given as Gradle properties, and
  `centralBundle` packs a bundle for the Maven Central Portal. Nothing is uploaded by the build.
- A `v*` tag publishes to `https://pvot-oss.github.io/Veya-sdk/maven` and makes a GitHub release.

## 0.4.0

Protocol version 4. Apps built against 0.3.0 keep working with Veya, and Veya keeps working with
them; nothing in version 3 was renumbered or removed.

### Added

- Signals: `AssistantSDK.signal(context, AssistantSignal(...))` tells Veya that something just
  happened in the app, with its type, item id, time, sensitivity, an optional short title and
  whether it is worth telling the user. Veya lists them for "what's new" and may show a quiet
  notification when the user allows it for the app.
- Two paths that work within Android's background limits: a one-way `ISignalSink` call while Veya
  is connected (Veya hands it over with the new `IContextProvider.attachSignalSink`), and an
  explicit broadcast otherwise, which wakes Veya. The broadcast goes only to a Veya signed with a
  pinned key, needs Veya's signature permission to receive, and carries a `PendingIntent` that
  proves which app sent it.
- `SignalParcel` and the signal limits (`MAX_SIGNAL_TITLE_CHARS`, `SIGNAL_BURST`,
  `SIGNAL_REFILL_MILLIS`) in `Protocol`, documented in docs/protocol.md.
- The sample app signals each item added to its shopping list.
- `ProtocolCompatTest` also pins the version 4 additions, and checks that a version 4 provider
  still answers a version 3 caller and ignores transactions from a later protocol.

## 0.3.0

The first release from this repository. The SDK was built inside the Veya repository and moved
here with its history; protocol version 3.

### Added

- The binder protocol: `IAssistantRegistry` for apps to call Veya, `IContextProvider` for Veya to
  call apps, framed parcelables that older readers can skip new fields of, and shared limits and
  codes in `Protocol`.
- The client API: `AssistantSDK`, `ContextProvider`, `ContextItem`, `ContextQuery`, `Sensitivity`
  and `AssistantConfig`, with every call checked against the caller's package and pinned signing
  certificate.
- No setup: the SDK's manifest merges in the provider service, guarded by Veya's bind permission, and the
  `<queries>` entries an app needs to reach Veya.
- Vocabulary (protocol 2): apps describe their data with `ContextType` and `ContextFlag`, the words
  people use for each kind of item and for flags such as "bought".
- Actions (protocol 3): apps declare `AssistantAction`s with typed slots and example requests
  through an `ActionProvider`, and run them when Veya asks.
- A standalone Gradle build, Maven POM metadata, REUSE compliance, a sample app, protocol docs and
  a test that fails the build on a breaking protocol change.

### Fixed

- Veya always gets an answer to `perform`, even when an app's action list throws or a slot name or
  value is null, instead of waiting out its timeout.
