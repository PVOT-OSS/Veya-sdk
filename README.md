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
Apps screen, and only up to the most sensitive kind of data the user allowed.

The SDK is licensed under the [Apache License 2.0](LICENSES/Apache-2.0.txt), so any app, open or
closed, can use it. Veya itself is AGPL-3.0-or-later.

| | |
| --- | --- |
| Coordinates | `org.prauga.assistant:assistant-sdk:0.4.0` |
| Min SDK | 23 |
| Protocol | version 4 ([docs/protocol.md](docs/protocol.md)) |

## Documentation

- [Add Veya to your app in 10 minutes](docs/quickstart.md)
- [Sharing context](docs/context.md): answering from your app's data, sensitivity and trust
- [Vocabulary](docs/vocabulary.md): the words that route a request to your app, and flags
- [Actions](docs/actions.md): letting the user do things in your app by asking
- [Signals](docs/signals.md): telling Veya the moment something happens
- [Stability promise](docs/stability.md): what may change and what never will
- [Binder protocol](docs/protocol.md): the wire contract between apps and Veya

The [`sample`](sample/) app is a complete, minimal integration: a shopping list with vocabulary and
a "bought" flag, actions to add an item and mark one bought, and a signal each time an item is
added. Build it with the SHA-256 of your Veya's signing certificate:

```sh
./gradlew :sample:assembleDebug -PveyaSignerSha256=<digest>
```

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

## Releasing

Releases go to Maven Central through the Central Portal, under the `org.prauga.assistant`
namespace. The build signs the publication and packs the bundle; it never uploads anything, and no
key or token is kept in the repository. Pass the signing key as Gradle properties, from
`~/.gradle/gradle.properties` or the environment:

| Property | Environment variable |
| --- | --- |
| `signingInMemoryKey`: the ASCII-armoured secret key | `ORG_GRADLE_PROJECT_signingInMemoryKey` |
| `signingInMemoryKeyId`: optional, for a subkey | `ORG_GRADLE_PROJECT_signingInMemoryKeyId` |
| `signingInMemoryKeyPassword` | `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword` |

```sh
./gradlew :sdk:apiCheck :sdk:testDebugUnitTest :sdk:centralBundle
```

writes `sdk/build/distributions/assistant-sdk-<version>-bundle.zip`: the AAR, sources, Javadoc,
Gradle module and POM with their signatures and checksums. Upload it in the Central Portal
(Publish Component) or with its Publisher API, using a Portal token. Without a key,
`publishToMavenLocal` still works, unsigned, and `centralBundle` stops with an error.

## Licence

Apache License 2.0. The project follows [REUSE](https://reuse.software/); `reuse lint` checks it.
