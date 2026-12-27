// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol;

import org.prauga.assistant.sdk.protocol.ActionParcel;
import org.prauga.assistant.sdk.protocol.ActionRequestParcel;
import org.prauga.assistant.sdk.protocol.ContextItemParcel;
import org.prauga.assistant.sdk.protocol.ContextQueryParcel;
import org.prauga.assistant.sdk.protocol.ContextTypeParcel;
import org.prauga.assistant.sdk.protocol.IActionCallback;
import org.prauga.assistant.sdk.protocol.IActionReplyCallback;
import org.prauga.assistant.sdk.protocol.ISignalSink;

interface IContextProvider {
    int protocolVersion() = 0;

    oneway void requestSync() = 1;

    ContextItemParcel[] query(in ContextQueryParcel query) = 2;

    String[] types() = 3;

    int maxSensitivity() = 4;

    ContextTypeParcel[] describe() = 5;

    ActionParcel[] actions() = 6;

    oneway void perform(String actionId, in String[] slotNames, in String[] slotValues, IActionCallback callback) = 7;

    oneway void attachSignalSink(ISignalSink sink) = 8;
    ActionParcel[] offers(int callerVersion) = 9;
    oneway void request(in ActionRequestParcel request, IActionReplyCallback callback) = 10;
    boolean trustsCaller() = 11;
}
