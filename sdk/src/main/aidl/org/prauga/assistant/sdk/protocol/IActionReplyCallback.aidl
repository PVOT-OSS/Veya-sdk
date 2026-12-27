// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol;

import org.prauga.assistant.sdk.protocol.ActionReplyParcel;

oneway interface IActionReplyCallback {
    void onReply(in ActionReplyParcel reply) = 0;
}
