// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/** What [AssistantSDK.status] found. */
public enum class AssistantStatus {
    /** No assistant that knows the SDK is installed. */
    NOT_INSTALLED,

    /**
     * One is installed, but gets nothing from your app: it is a test build and your app is not, or
     * it is not signed with a key in [AssistantConfig.trustedSigners].
     */
    NOT_TRUSTED,

    /** One is installed and trusted; the user decides in it whether to turn your app on. */
    READY,
}
