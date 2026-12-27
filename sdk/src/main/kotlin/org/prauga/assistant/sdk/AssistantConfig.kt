// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/**
 * Which assistant the SDK answers. You need none of this for Veya: an app with the SDK is found and
 * connected once the user turns it on there.
 *
 * @property assistantPackages the package names the assistant may run as.
 * @property trustedSigners SHA-256 digests of signing certificates, as hex with or without colons.
 *   When there are any, only an assistant signed with one of them is answered; without, its package
 *   name and Veya's permission are enough. Checked when the config is made.
 */
public data class AssistantConfig(
    val assistantPackages: Set<String> = DEFAULT_PACKAGES,
    val trustedSigners: Set<String> = emptySet(),
) {
    init {
        trustedSigners.forEach(CallerVerifier::parseHex)
    }

    public companion object {
        internal const val TEST_BUILD = "org.prauga.assistant.dev"

        public val DEFAULT_PACKAGES: Set<String> = setOf("org.prauga.assistant", TEST_BUILD)
    }
}
