// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/** Your app's data and its words, as the assistant may read them. */
public interface ContextProvider {
    /** Your vocabulary: the kinds of item you share and the words people use for them. */
    public val types: List<ContextType>

    /** The most sensitive kind of item you ever return; anything above it is dropped. */
    public val maxSensitivity: Sensitivity

    /**
     * Returns the items matching [query], newest or best first. Called on a background thread; the
     * assistant waits about 300 ms before going on without your answer, so read from memory or a
     * fast local index.
     */
    public suspend fun query(query: ContextQuery): List<ContextItem>
}
