// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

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
