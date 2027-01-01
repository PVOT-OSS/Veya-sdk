<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: Apache-2.0
-->

# Contributing

```sh
./gradlew detekt :sdk:assembleRelease :sdk:testDebugUnitTest :sdk:apiCheck :sample:assembleDebug
```

If that passes, send it.

Changed the public API on purpose? Run `./gradlew :sdk:apiDump` and commit the dump. If
`ProtocolCompatTest` fails, you just broke apps people already have; read
[docs/protocol.md](docs/protocol.md).

- Sign off your commits (`git commit -s`).
- Small commits, one line each, starting with `feat:` or `fix:`.
- The binder protocol only ever grows; see [docs/stability.md](docs/stability.md).
- If an AI tool helped, add an `Assisted-By:` trailer.
