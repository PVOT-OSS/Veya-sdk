<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Stability promise

An app ships with the SDK version it was built with and may stay installed for years, while Veya
keeps updating. Two things therefore have to hold still: the **binder protocol** between an
installed app and Veya, and the **Kotlin API** an app compiles against. This page says what may
change and what never will. It applies from 1.0.0.

## The binder protocol: append-only, forever

The protocol never breaks, not even in a new major version of the SDK. An app built against any
release keeps working with every later Veya, and Veya keeps working with it.

Never changes:

- an AIDL method's name, parameters, return type, one-way flag or transaction code;
- the order and type of the fields a parcelable writes;
- the value of a constant: intent actions, extras, the permission name, status and result codes,
  slot kind names, sensitivity codes; and no value is reused for something else;
- the name of the SDK's provider service, `org.prauga.assistant.sdk.ContextProviderService`, which
  apps may refer to in their manifest;
- `Protocol.VERSION` never goes down.

May change, in a new protocol version:

- new methods, with the next free transaction code, used only with a peer that reports the version
  that added them;
- new fields at the end of a parcelable frame, which older readers skip;
- new broadcast extras, which older readers ignore;
- new constants;
- higher limits. A receiver keeps accepting, and cutting to, the older limits when its peer is
  older.

[protocol.md](protocol.md) describes every version. `ProtocolCompatTest` pins the version, every
method, transaction code and one-way flag, and checks that a newer provider still answers an
older caller; changing any pinned value fails the build.

## The Kotlin API: semantic versioning

The public API is what `sdk/api/sdk.api` lists: the classes in `org.prauga.assistant.sdk` that apps
use, and the protocol types in `org.prauga.assistant.sdk.protocol` that Veya uses. Everything else
is `internal` and may change in any release.

Within a major version (all of 1.x):

- nothing in the API is removed or renamed, and no signature changes, so an app built against 1.0
  runs and compiles unchanged against any 1.x;
- a new property of a class such as `AssistantSignal` or `ContextItem` comes last, with a default,
  and the old constructor and `copy` stay (hidden from new code) so compiled apps still link;
- a new member of `ContextProvider` or `ActionProvider` has a default implementation;
- `SlotKind` may gain entries, as the protocol may add slot kinds, so a `when` over it needs an
  `else`. `Sensitivity` keeps its three levels;
- something is deprecated for at least one minor release before a major version removes it;
- `minSdk` is raised only in a major version.

A minor version may add API; a patch version only fixes behaviour.

`./gradlew :sdk:apiCheck` compares the compiled API with `sdk/api/sdk.api` and fails on any
difference. An intended addition updates the dump with `./gradlew :sdk:apiDump` in the same
commit, so every API change is visible in review.

## Not part of the promise

These belong to Veya and get better without a new SDK:

- how Veya matches requests to your words and actions, ranks items and words its replies;
- timeouts, cache lifetimes, rate limits and how long Veya keeps signals; the reference pages give
  today's values so you can design for them;
- what Veya shows in its own screens.

The SDK may also start trusting more Veya builds out of the box (official signing certificates and
package names), which needs no change in your app.
