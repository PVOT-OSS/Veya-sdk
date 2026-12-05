// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import android.app.Activity
import android.os.Bundle

/**
 * Adds the item named in the `item` extra and closes, with no screen. Started from a computer, it
 * adds an item while Veya is not connected, so the signal goes out as a broadcast: `adb shell am
 * start -n org.prauga.assistant.sample/.AddItemActivity --es item eggs`.
 */
class AddItemActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent
            .getStringExtra(EXTRA_ITEM)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { (application as SampleApplication).list.add(it) }
        finish()
    }

    private companion object {
        const val EXTRA_ITEM = "item"
    }
}
