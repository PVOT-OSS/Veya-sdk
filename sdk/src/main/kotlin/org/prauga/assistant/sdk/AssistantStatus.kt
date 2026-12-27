// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

/** What [AssistantSDK.status] found. */
public enum class AssistantStatus {
    /** No assistant that knows the SDK is installed. */
    NOT_INSTALLED,

    /**
     * One is installed, but its signing certificate is not trusted, so it gets nothing from your
     * app. Pin it with [AssistantConfig.additionalTrustedSigners].
     */
    NOT_TRUSTED,

    /** One is installed and trusted; the user decides in it whether to turn your app on. */
    READY,
}
