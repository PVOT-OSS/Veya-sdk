// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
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

    /** Shares data and offers actions in one go; see [AssistantBuilder]. */
    public fun register(build: AssistantBuilder.() -> Unit) {
        val built = AssistantBuilder().apply(build)
        provider.set(built.contextProvider())
        actionProvider.set(built.actionProvider())
    }

    /** Whether Veya is here and gets anything from your app, to show or to find out why not. */
    public fun status(context: Context): AssistantStatus {
        val app = context.applicationContext
        val installed =
            config.get().assistantPackages.filter {
                app.packageManager.resolveService(
                    Intent(Protocol.ACTION_REGISTRY).setPackage(it),
                    0,
                ) != null
            }
        return when {
            installed.isEmpty() -> AssistantStatus.NOT_INSTALLED
            installed.any(verifier(app)::isTrustedPackage) -> AssistantStatus.READY
            else -> AssistantStatus.NOT_TRUSTED
        }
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
     * the signal goes there one-way; otherwise it is broadcast to each installed Veya you trust,
     * which works even when Veya is not running. Returns false when there is none.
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
                pinnedSha256 = current.trustedSigners,
                assistantPackages = current.assistantPackages,
                signedLikeUs = {
                    packages.checkSignatures(context.packageName, it) ==
                        PackageManager.SIGNATURE_MATCH
                },
                allowTestBuild =
                    context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
                onRefused = ::warnOnce,
            )
        verifier.compareAndSet(null, created)
        return verifier.get() ?: created
    }

    private val warned = AtomicBoolean()

    private fun warnOnce(assistant: String, signer: SignerSet) {
        val digest = signer.digests.lastOrNull() ?: return
        if (!warned.compareAndSet(false, true)) return
        val hex = digest.joinToString("") { "%02x".format(it) }
        Log.w(TAG, "$assistant is not trusted and gets nothing; its certificate has SHA-256 $hex")
    }

    internal val runner = ActionRunner()

    internal fun provider(): ContextProvider? = provider.get()

    internal fun actionProvider(): ActionProvider? = actionProvider.get()
}
