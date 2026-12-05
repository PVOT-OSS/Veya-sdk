// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk.protocol;

import org.prauga.assistant.sdk.protocol.SignalParcel;

oneway interface ISignalSink {
    void signal(in SignalParcel signal) = 0;
}
