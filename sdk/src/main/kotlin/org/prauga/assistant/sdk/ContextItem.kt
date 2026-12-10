// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

public data class ContextItem(
    val id: String,
    val type: String,
    val title: String,
    val timestamp: Long,
    val sensitivity: Sensitivity,
    val content: String = "",
    val expiresAt: Long? = null,
    val metadata: Map<String, String> = emptyMap(),
)

public enum class Sensitivity {
    PUBLIC,
    PERSONAL,
    SENSITIVE,
}

public data class ContextQuery(
    val text: String?,
    val types: Set<String>,
    val since: Long?,
    val limit: Int,
)
