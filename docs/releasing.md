<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Releasing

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
