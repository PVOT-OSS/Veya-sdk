// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import java.util.concurrent.atomic.AtomicReference
import org.prauga.assistant.sdk.protocol.IAssistantRegistry
import org.prauga.assistant.sdk.protocol.ISignalSink
import org.prauga.assistant.sdk.protocol.Protocol

/** The entry point: register what your app offers and send signals. Safe from any thread. */
public object AssistantSDK {
    private val config = AtomicReference(AssistantConfig())
    private val provider = AtomicReference<ContextProvider?>(null)
    private val actionProvider = AtomicReference<ActionProvider?>(null)
    private val verifier = AtomicReference<CallerVerifier?>(null)
    private val signalSink = AtomicReference<ISignalSink?>(null)

    /** Shares the data of [contextProvider], replacing one registered before. */
    public fun registerContextProvider(contextProvider: ContextProvider) {
        provider.set(contextProvider)
    }

    /** Stops sharing data; the assistant then gets no items and no vocabulary. */
    public fun unregisterContextProvider() {
        provider.set(null)
    }

    /**
     * Offers the actions of [provider] to the assistant; it reads them the next time it connects.
     */
    public fun registerActionProvider(provider: ActionProvider) {
        actionProvider.set(provider)
    }

    /** Stops offering actions. */
    public fun unregisterActionProvider() {
        actionProvider.set(null)
    }

    /** Replaces the [AssistantConfig]; call it before registering providers. */
    public fun configure(assistantConfig: AssistantConfig) {
        config.set(assistantConfig)
        verifier.set(null)
    }

    /**
     * Tells the assistant your data changed, so it drops what it cached of it. The assistant rate
     * limits these calls; send one per batch of changes.
     */
    public fun notifyChanged(context: Context) {
        val app = context.applicationContext
        config.get().assistantPackages.forEach { assistant ->
            val target = Intent(Protocol.ACTION_REGISTRY).setPackage(assistant)
            val connection =
                object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                        try {
                            IAssistantRegistry.Stub.asInterface(service)
                                .notifyChanged(app.packageName)
                        } catch (e: RemoteException) {
                            app.unbindService(this)
                            return
                        }
                        app.unbindService(this)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) = Unit
                }
            if (!app.bindService(target, connection, Context.BIND_AUTO_CREATE))
                app.unbindService(connection)
        }
    }

    /**
     * Tells Veya that [signal] just happened. Returns at once: while Veya is reachable over binder
     * the signal goes there one-way; otherwise it is broadcast to each installed Veya signed with a
     * pinned key, which works even when Veya is not running. Returns false when no trusted Veya
     * could be given it, for example before [configure] pinned Veya's signer.
     *
     * Veya keeps a signal only when the user turned your app on and the signal is no more sensitive
     * than they allowed, and it accepts [Protocol.SIGNAL_BURST] signals at once, then one every
     * [Protocol.SIGNAL_REFILL_MILLIS] milliseconds; send what matters, not every change.
     */
    public fun signal(context: Context, signal: AssistantSignal): Boolean {
        val app = context.applicationContext
        val trusted = verifier(app)
        val sender by lazy { SignalBroadcast.sender(app) }
        return SignalSender(
                sink = signalSink::get,
                dropSink = { signalSink.compareAndSet(it, null) },
                assistants = { config.get().assistantPackages },
                trusted = trusted::isTrustedPackage,
                broadcast = { assistant, parcel ->
                    SignalBroadcast.send(app, SignalBroadcast.intent(assistant, parcel, sender))
                },
            )
            .send(signal.toParcel())
    }

    /** Keeps the sink a verified Veya gave this app, until Veya's process dies. */
    internal fun attachSignalSink(sink: ISignalSink) {
        signalSink.set(sink)
        try {
            sink.asBinder().linkToDeath({ signalSink.compareAndSet(sink, null) }, 0)
        } catch (e: RemoteException) {
            signalSink.compareAndSet(sink, null)
        }
    }

    internal fun verifier(context: Context): CallerVerifier {
        verifier.get()?.let {
            return it
        }
        val packages = context.applicationContext.packageManager
        val current = config.get()
        val created =
            CallerVerifier(
                packagesForUid = packages::getPackagesForUid,
                signers = PackageSigners(packages)::of,
                trustedSha256 = OfficialSigners.SHA256 + current.additionalTrustedSigners,
                assistantPackages = current.assistantPackages,
            )
        verifier.compareAndSet(null, created)
        return verifier.get() ?: created
    }

    internal fun provider(): ContextProvider? = provider.get()

    internal fun actionProvider(): ActionProvider? = actionProvider.get()
}
