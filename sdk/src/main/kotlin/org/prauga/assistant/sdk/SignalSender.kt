// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.app.BroadcastOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.RemoteException
import org.prauga.assistant.sdk.protocol.ISignalSink
import org.prauga.assistant.sdk.protocol.Protocol
import org.prauga.assistant.sdk.protocol.SignalParcel

/**
 * Hands a signal to Veya: over the sink Veya gave the app while it is reachable, otherwise as a
 * broadcast to each assistant package signed with a pinned key.
 */
internal class SignalSender(
    private val sink: () -> ISignalSink?,
    private val dropSink: (ISignalSink) -> Unit,
    private val assistants: () -> Set<String>,
    private val trusted: (String) -> Boolean,
    private val broadcast: (assistant: String, signal: SignalParcel) -> Unit,
) {
    fun send(signal: SignalParcel): Boolean {
        sink()?.let { open ->
            try {
                open.signal(signal)
                return true
            } catch (e: RemoteException) {
                dropSink(open)
            }
        }
        var sent = false
        for (assistant in assistants()) {
            if (!trusted(assistant)) continue
            broadcast(assistant, signal)
            sent = true
        }
        return sent
    }
}

/** The broadcast form of a signal; see docs/protocol.md. */
internal object SignalBroadcast {
    fun intent(assistant: String, signal: SignalParcel, sender: PendingIntent): Intent =
        Intent(Protocol.ACTION_SIGNAL)
            .setPackage(assistant)
            .putExtra(Protocol.EXTRA_VERSION, Protocol.VERSION)
            .putExtra(Protocol.EXTRA_SENDER, sender)
            .putExtra(Protocol.EXTRA_SIGNAL_TYPE, signal.type)
            .putExtra(Protocol.EXTRA_SIGNAL_ITEM_ID, signal.itemId)
            .putExtra(Protocol.EXTRA_SIGNAL_TIMESTAMP, signal.timestamp)
            .putExtra(Protocol.EXTRA_SIGNAL_SENSITIVITY, signal.sensitivity)
            .putExtra(Protocol.EXTRA_SIGNAL_TITLE, signal.title)
            .putExtra(Protocol.EXTRA_SIGNAL_NOTIFY, signal.notify)
            .putExtra(Protocol.EXTRA_SIGNAL_LINK, signal.link)

    /**
     * A token only this app can create: Veya reads its creator to learn who sent the broadcast.
     * Nothing ever sends it.
     */
    fun sender(app: Context): PendingIntent =
        PendingIntent.getBroadcast(
            app,
            0,
            Intent(Protocol.ACTION_SIGNAL_SENDER).setPackage(app.packageName),
            PendingIntent.FLAG_IMMUTABLE,
        )

    /** Only a receiver holding Veya's signature permission gets it. */
    fun send(app: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = BroadcastOptions.makeBasic().setShareIdentityEnabled(true)
            app.sendBroadcast(intent, Protocol.PERMISSION_BIND_PROVIDER, options.toBundle())
        } else {
            app.sendBroadcast(intent, Protocol.PERMISSION_BIND_PROVIDER)
        }
    }
}
