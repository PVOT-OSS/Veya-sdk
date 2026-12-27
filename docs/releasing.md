<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Releasing

1. Set `version` in `gradle.properties`, and the version in `docs/quickstart.md` and
   `CHANGELOG.md`. Merge to `main`.
2. Tag that commit `v<version>` and push the tag.

The Release workflow checks the tag against the version, builds and tests, publishes to
`https://pvot-oss.github.io/Veya-sdk/maven` (the `gh-pages` branch) and creates the GitHub release.
A published version is never overwritten.

## Maven Central

The build can also pack a release for the Central Portal, under the `org.prauga.assistant`
namespace. It signs the publication and packs the bundle; it never uploads anything, and no
key or token is kept in the repository. Pass the signing key as Gradle properties, from
`~/.gradle/gradle.properties` or the environment:

| Property | Environment variable |
| --- | --- |
| `signingInMemoryKey`: the ASCII-armoured secret key | `ORG_GRADLE_PROJECT_signingInMemoryKey` |
| `signingInMemoryKeyId`: optional, for a subkey | `ORG_GRADLE_PROJECT_signingInMemoryKeyId` |
| `signingInMemoryKeyPassword` | `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword` |

```sh
./gradlew :sdk:apiCheck :sdk:testDebugUnitTest :sdk:centralBundle :testing:centralBundle
```

writes `build/distributions/<artifact>-<version>-bundle.zip` in each module: the AAR, sources, Javadoc,
Gradle module and POM with their signatures and checksums. Upload it in the Central Portal
(Publish Component) or with its Publisher API, using a Portal token. Without a key,
`publishToMavenLocal` still works, unsigned, and `centralBundle` stops with an error.
