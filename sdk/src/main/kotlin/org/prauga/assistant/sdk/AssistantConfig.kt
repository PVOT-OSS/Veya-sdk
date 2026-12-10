// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/**
 * Which assistant the SDK answers.
 *
 * @property additionalTrustedSigners SHA-256 digests of the signing certificates of the assistant
 *   builds you trust, as hex with or without colons. Checked when the config is made.
 * @property assistantPackages the package names the assistant may run as.
 */
public data class AssistantConfig(
    val additionalTrustedSigners: Set<String> = emptySet(),
    val assistantPackages: Set<String> = DEFAULT_PACKAGES,
) {
    init {
        additionalTrustedSigners.forEach(CallerVerifier::parseHex)
    }

    public companion object {
        public val DEFAULT_PACKAGES: Set<String> =
            setOf("org.prauga.assistant", "org.prauga.assistant.dev")
    }
}
