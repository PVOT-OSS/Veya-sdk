// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

public interface ContextProvider {
    public val types: List<ContextType>

    public val maxSensitivity: Sensitivity

    public fun query(query: ContextQuery): List<ContextItem>
}
