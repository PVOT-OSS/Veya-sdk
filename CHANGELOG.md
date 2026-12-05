<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Changelog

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
