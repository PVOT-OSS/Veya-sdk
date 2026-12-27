// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import org.prauga.assistant.sdk.protocol.Protocol
import org.prauga.assistant.sdk.protocol.SignalParcel

/**
 * Something that just happened in your app that Veya may want to know about: "a new message from
 * Sam", "a delivery arrives today", "milk was added to the shopping list".
 *
 * @property type what kind of item it is about; use the id of one of your [ContextType]s, so Veya
 *   can match it with what your provider shares.
 * @property itemId the id of that item, as your provider reports it. A newer signal about the same
 *   type and id replaces the older one.
 * @property title a short line for the user, such as "New message from Sam". It is cut to
 *   [Protocol.MAX_SIGNAL_TITLE_CHARS] characters and line breaks become spaces.
 * @property timestamp when it happened, in epoch milliseconds.
 * @property sensitivity how private the signal is; Veya drops it when the user allowed less.
 * @property notify whether it is worth telling the user now. Veya shows a quiet notification only
 *   when the user also turned notifications on for your app; it is off by default.
 * @property link a URI that opens it in your app; see [ContextItem.link].
 */
public data class AssistantSignal(
    val type: String,
    val itemId: String,
    val title: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val sensitivity: Sensitivity = Sensitivity.PERSONAL,
    val notify: Boolean = false,
    val link: String? = null,
) {
    init {
        checkLink(link)
        require(type.isNotBlank() && type.length <= Protocol.MAX_TYPE_CHARS) {
            "A signal's type is 1 to ${Protocol.MAX_TYPE_CHARS} characters"
        }
        require(itemId.isNotBlank() && itemId.length <= Protocol.MAX_ID_CHARS) {
            "A signal's item id is 1 to ${Protocol.MAX_ID_CHARS} characters"
        }
    }

    internal fun toParcel(): SignalParcel =
        SignalParcel(
            type = type,
            itemId = itemId,
            timestamp = timestamp,
            sensitivity = sensitivity.toCode(),
            title =
                title
                    ?.replace(LINE_BREAK, " ")
                    ?.trim()
                    ?.take(Protocol.MAX_SIGNAL_TITLE_CHARS)
                    ?.ifEmpty { null },
            notify = notify,
            link = link,
        )

    private companion object {
        val LINE_BREAK = Regex("[\\r\\n]+")
    }
}
