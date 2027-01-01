// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sample

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** Shows the item a link names; Veya opens it from an answer or a notification. */
class ItemActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.data?.lastPathSegment
        val name = id?.let { (application as SampleApplication).list.name(it) }
        setContentView(
            TextView(this).apply {
                text = name ?: getString(R.string.item_gone)
                textSize = TEXT_SP
                val padding = (PADDING_DP * resources.displayMetrics.density).toInt()
                setPadding(padding, padding * 2, padding, padding)
            },
        )
    }

    private companion object {
        const val TEXT_SP = 32f
        const val PADDING_DP = 48
    }
}
