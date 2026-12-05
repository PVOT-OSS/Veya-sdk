// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

object Protocol {
    const val VERSION = 4
    const val VERSION_DESCRIBE = 2
    const val VERSION_ACTIONS = 3
    const val VERSION_SIGNALS = 4

    const val ACTION_REGISTRY = "org.prauga.assistant.sdk.action.REGISTRY"
    const val ACTION_PROVIDER = "org.prauga.assistant.sdk.action.PROVIDER"
    const val PERMISSION_BIND_PROVIDER = "org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER"

    /** Broadcast an app sends to Veya with a signal when no binder connection is open. */
    const val ACTION_SIGNAL = "org.prauga.assistant.sdk.action.SIGNAL"

    /** Action of the sender token: a PendingIntent that only proves who sent a signal. */
    const val ACTION_SIGNAL_SENDER = "org.prauga.assistant.sdk.action.SIGNAL_SENDER"

    const val EXTRA_VERSION = "org.prauga.assistant.sdk.extra.VERSION"
    const val EXTRA_SENDER = "org.prauga.assistant.sdk.extra.SENDER"
    const val EXTRA_SIGNAL_TYPE = "org.prauga.assistant.sdk.extra.SIGNAL_TYPE"
    const val EXTRA_SIGNAL_ITEM_ID = "org.prauga.assistant.sdk.extra.SIGNAL_ITEM_ID"
    const val EXTRA_SIGNAL_TIMESTAMP = "org.prauga.assistant.sdk.extra.SIGNAL_TIMESTAMP"
    const val EXTRA_SIGNAL_SENSITIVITY = "org.prauga.assistant.sdk.extra.SIGNAL_SENSITIVITY"
    const val EXTRA_SIGNAL_TITLE = "org.prauga.assistant.sdk.extra.SIGNAL_TITLE"
    const val EXTRA_SIGNAL_NOTIFY = "org.prauga.assistant.sdk.extra.SIGNAL_NOTIFY"

    const val MAX_ITEMS_PER_CALL = 500
    const val MAX_ID_CHARS = 128
    const val MAX_TYPE_CHARS = 64
    const val MAX_TITLE_CHARS = 200
    const val MAX_CONTENT_CHARS = 2_000
    const val MAX_METADATA_ENTRIES = 16
    const val MAX_METADATA_CHARS = 200
    const val MAX_TYPES = 32
    const val MAX_SYNONYMS = 16
    const val MAX_FLAGS = 8
    const val MAX_WORD_CHARS = 40
    const val MAX_ACTIONS = 32
    const val MAX_ACTION_ID_CHARS = 64
    const val MAX_ACTION_NAME_CHARS = 60
    const val MAX_DESCRIPTION_CHARS = 200
    const val MAX_SLOTS = 8
    const val MAX_SLOT_NAME_CHARS = 32
    const val MIN_EXAMPLES = 3
    const val MAX_EXAMPLES = 10
    const val MAX_EXAMPLE_CHARS = 120
    const val MAX_SLOT_VALUE_CHARS = 500
    const val MAX_RESULT_CHARS = 300
    const val MAX_SIGNAL_TITLE_CHARS = 120

    /** Signals Veya takes from one app at once, then one more every [SIGNAL_REFILL_MILLIS]. */
    const val SIGNAL_BURST = 10
    const val SIGNAL_REFILL_MILLIS = 6_000L

    const val SLOT_TEXT = "text"
    const val SLOT_NUMBER = "number"
    const val SLOT_DURATION = "duration"
    const val SLOT_TIME = "time"
    const val SLOT_DATE = "date"
    const val SLOT_PERSON = "person"
    const val SLOT_PLACE = "place"

    const val SENSITIVITY_PUBLIC = 0
    const val SENSITIVITY_PERSONAL = 1
    const val SENSITIVITY_SENSITIVE = 2

    const val RESULT_NOT_ENABLED = -1
    const val RESULT_CALLER_MISMATCH = -2
    const val RESULT_TOO_MANY_ITEMS = -3
    const val RESULT_QUOTA_EXCEEDED = -4
    const val RESULT_INVALID_ITEM = -5
    const val RESULT_RATE_LIMITED = -6

    const val NO_EXPIRY = -1L

    const val ACTION_DONE = 0
    const val ACTION_FAILED = 1
    const val ACTION_UNKNOWN = 2
    const val ACTION_REFUSED = 3
}
