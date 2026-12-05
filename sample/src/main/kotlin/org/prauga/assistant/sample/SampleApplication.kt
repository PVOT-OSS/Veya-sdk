// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import android.app.Application
import org.prauga.assistant.sdk.AssistantConfig
import org.prauga.assistant.sdk.AssistantSDK

class SampleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val signer = getString(R.string.veya_signer_sha256)
        if (signer.isNotBlank()) {
            AssistantSDK.configure(AssistantConfig(additionalTrustedSigners = setOf(signer)))
        }
        val list = ShoppingList(onChange = { AssistantSDK.notifyChanged(this) })
        AssistantSDK.registerContextProvider(list)
        AssistantSDK.registerActionProvider(list)
    }
}
