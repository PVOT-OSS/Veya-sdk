// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol

/** Versions, names, limits and codes of the binder protocol; see docs/protocol.md. */
public object Protocol {
    public const val VERSION: Int = 5
    public const val VERSION_DESCRIBE: Int = 2
    public const val VERSION_ACTIONS: Int = 3
    public const val VERSION_SIGNALS: Int = 4
    public const val VERSION_REQUESTS: Int = 5

    public const val ACTION_REGISTRY: String = "org.prauga.assistant.sdk.action.REGISTRY"
    public const val ACTION_PROVIDER: String = "org.prauga.assistant.sdk.action.PROVIDER"
    public const val PERMISSION_BIND_PROVIDER: String =
        "org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER"

    /** Broadcast an app sends to Veya with a signal when no binder connection is open. */
    public const val ACTION_SIGNAL: String = "org.prauga.assistant.sdk.action.SIGNAL"

    /** Action of the sender token: a PendingIntent that only proves who sent a signal. */
    public const val ACTION_SIGNAL_SENDER: String = "org.prauga.assistant.sdk.action.SIGNAL_SENDER"

    public const val EXTRA_VERSION: String = "org.prauga.assistant.sdk.extra.VERSION"
    public const val EXTRA_SENDER: String = "org.prauga.assistant.sdk.extra.SENDER"
    public const val EXTRA_SIGNAL_TYPE: String = "org.prauga.assistant.sdk.extra.SIGNAL_TYPE"
    public const val EXTRA_SIGNAL_ITEM_ID: String = "org.prauga.assistant.sdk.extra.SIGNAL_ITEM_ID"
    public const val EXTRA_SIGNAL_TIMESTAMP: String =
        "org.prauga.assistant.sdk.extra.SIGNAL_TIMESTAMP"
    public const val EXTRA_SIGNAL_SENSITIVITY: String =
        "org.prauga.assistant.sdk.extra.SIGNAL_SENSITIVITY"
    public const val EXTRA_SIGNAL_TITLE: String = "org.prauga.assistant.sdk.extra.SIGNAL_TITLE"
    public const val EXTRA_SIGNAL_NOTIFY: String = "org.prauga.assistant.sdk.extra.SIGNAL_NOTIFY"
    public const val EXTRA_SIGNAL_LINK: String = "org.prauga.assistant.sdk.extra.SIGNAL_LINK"

    public const val MAX_ITEMS_PER_CALL: Int = 500
    public const val MAX_ID_CHARS: Int = 128
    public const val MAX_TYPE_CHARS: Int = 64
    public const val MAX_TITLE_CHARS: Int = 200
    public const val MAX_CONTENT_CHARS: Int = 2_000
    public const val MAX_METADATA_ENTRIES: Int = 16
    public const val MAX_METADATA_CHARS: Int = 200
    public const val MAX_TYPES: Int = 32
    public const val MAX_SYNONYMS: Int = 16
    public const val MAX_FLAGS: Int = 8
    public const val MAX_WORD_CHARS: Int = 40
    public const val MAX_ACTIONS: Int = 32
    public const val MAX_ACTION_ID_CHARS: Int = 64
    public const val MAX_ACTION_NAME_CHARS: Int = 60
    public const val MAX_DESCRIPTION_CHARS: Int = 200
    public const val MAX_SLOTS: Int = 8
    public const val MAX_SLOT_NAME_CHARS: Int = 32
    public const val MIN_EXAMPLES: Int = 3
    public const val MAX_EXAMPLES: Int = 10
    public const val MAX_EXAMPLE_CHARS: Int = 120
    public const val MAX_SLOT_VALUE_CHARS: Int = 500
    public const val MAX_RESULT_CHARS: Int = 300
    public const val MAX_SIGNAL_TITLE_CHARS: Int = 120
    public const val MAX_LINK_CHARS: Int = 500
    public const val MAX_QUESTION_CHARS: Int = 120
    public const val MAX_SLOT_CHOICES: Int = 12
    public const val MAX_CHOICE_CHARS: Int = 60
    public const val MAX_OPTIONS: Int = 6
    public const val MAX_TOKEN_CHARS: Int = 200

    /** Characters of all the items in one answer together, so it fits a binder transaction. */
    public const val MAX_ANSWER_CHARS: Int = 200_000

    /** Signals Veya takes from one app at once, then one more every [SIGNAL_REFILL_MILLIS]. */
    public const val SIGNAL_BURST: Int = 10
    public const val SIGNAL_REFILL_MILLIS: Long = 6_000L

    public const val SLOT_TEXT: String = "text"
    public const val SLOT_NUMBER: String = "number"
    public const val SLOT_DURATION: String = "duration"
    public const val SLOT_TIME: String = "time"
    public const val SLOT_DATE: String = "date"
    public const val SLOT_PERSON: String = "person"
    public const val SLOT_PLACE: String = "place"

    public const val SENSITIVITY_PUBLIC: Int = 0
    public const val SENSITIVITY_PERSONAL: Int = 1
    public const val SENSITIVITY_SENSITIVE: Int = 2

    public const val RESULT_NOT_ENABLED: Int = -1
    public const val RESULT_CALLER_MISMATCH: Int = -2
    public const val RESULT_TOO_MANY_ITEMS: Int = -3
    public const val RESULT_QUOTA_EXCEEDED: Int = -4
    public const val RESULT_INVALID_ITEM: Int = -5
    public const val RESULT_RATE_LIMITED: Int = -6

    public const val NO_EXPIRY: Long = -1L

    public const val ACTION_DONE: Int = 0
    public const val ACTION_FAILED: Int = 1
    public const val ACTION_UNKNOWN: Int = 2
    public const val ACTION_REFUSED: Int = 3
    public const val ACTION_CHOOSE: Int = 4

    public const val EFFECT_READS: Int = 0
    public const val EFFECT_CHANGES: Int = 1
    public const val EFFECT_CONFIRM: Int = 2
}
