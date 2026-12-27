// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import android.app.Application
import org.prauga.assistant.sdk.AssistantConfig
import org.prauga.assistant.sdk.AssistantSDK
import org.prauga.assistant.sdk.AssistantSignal

class SampleApplication : Application() {
    lateinit var list: ShoppingList
        private set

    override fun onCreate() {
        super.onCreate()
        val signer = getString(R.string.veya_signer_sha256)
        if (signer.isNotBlank()) {
            AssistantSDK.configure(AssistantConfig(additionalTrustedSigners = setOf(signer)))
        }
        list =
            ShoppingList(
                onChange = { AssistantSDK.notifyChanged(this) },
                // Tells Veya at once; it may show a quiet notification if the user allowed it.
                onAdded = { id, name ->
                    AssistantSDK.signal(
                        this,
                        AssistantSignal(
                            type = ShoppingList.TYPE,
                            itemId = id,
                            title = "Added $name to the shopping list",
                            notify = true,
                            link = ShoppingList.link(id),
                        ),
                    )
                },
            )
        AssistantSDK.registerContextProvider(list)
        AssistantSDK.registerActionProvider(list)
    }
}
