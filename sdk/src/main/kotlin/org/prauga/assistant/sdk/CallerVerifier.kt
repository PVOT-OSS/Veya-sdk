// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

internal class CallerVerifier(
    private val packagesForUid: (Int) -> Array<String>?,
    private val signers: (String) -> SignerSet?,
    pinnedSha256: Set<String>,
    private val assistantPackages: Set<String>,
    /** Whether a package is signed like this app: then the same developer made both. */
    private val signedLikeUs: (String) -> Boolean = { false },
    /** Whether to answer a test build of the assistant, whose name anyone could publish under. */
    private val allowTestBuild: Boolean = false,
    private val onRefused: (packageName: String, signer: SignerSet) -> Unit = { _, _ -> },
) {
    private val pinned: List<ByteArray> = pinnedSha256.map(::parseHex)

    fun isTrusted(uid: Int): Boolean {
        val names = packagesForUid(uid) ?: return false
        return names.any(::isTrustedPackage)
    }

    /** Whether [packageName] is an assistant this app answers. */
    fun isTrustedPackage(packageName: String): Boolean {
        if (packageName !in assistantPackages) return false
        val signer = signers(packageName) ?: return false
        if (signedLikeUs(packageName)) return true
        val trusted =
            if (pinned.isEmpty()) packageName != AssistantConfig.TEST_BUILD || allowTestBuild
            else signer.isPinned()
        if (!trusted) onRefused(packageName, signer)
        return trusted
    }

    private fun SignerSet.isPinned(): Boolean =
        when (this) {
            is SignerSet.Multiple -> digests.isNotEmpty() && digests.all(::isPinned)
            is SignerSet.Lineage -> digests.any(::isPinned)
        }

    private fun isPinned(digest: ByteArray): Boolean = pinned.any { it.contentEquals(digest) }

    companion object {
        fun parseHex(text: String): ByteArray {
            val clean = text.filter { it.isLetterOrDigit() }
            require(
                clean.length == SHA256_HEX_CHARS && clean.all { it.digitToIntOrNull(HEX) != null },
            ) {
                "A SHA-256 digest has $SHA256_HEX_CHARS hex characters"
            }
            return ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(HEX).toByte()
            }
        }

        private const val SHA256_HEX_CHARS = 64
        private const val HEX = 16
    }
}

internal sealed interface SignerSet {
    val digests: List<ByteArray>

    class Multiple(override val digests: List<ByteArray>) : SignerSet

    class Lineage(override val digests: List<ByteArray>) : SignerSet
}
