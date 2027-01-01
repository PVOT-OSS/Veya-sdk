// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.assistant.sdk

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Starts [block] on this thread and hands its outcome to [done], on whatever thread it ends. An
 * [Error] is the app's to crash on, not an outcome.
 */
internal fun <T> start(block: suspend () -> T, done: (Result<T>) -> Unit) {
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) { result ->
            result.exceptionOrNull()?.let { if (it is Error) throw it }
            done(result)
        },
    )
}

/** Runs [block] to its end for a caller that waits, or null after [limitMillis]. */
internal fun <T> await(limitMillis: Long, block: suspend () -> T): Result<T>? {
    val outcome = AtomicReference<Result<T>?>(null)
    val ended = CountDownLatch(1)
    start(block) {
        outcome.set(it)
        ended.countDown()
    }
    return if (ended.await(limitMillis, TimeUnit.MILLISECONDS)) outcome.get() else null
}
