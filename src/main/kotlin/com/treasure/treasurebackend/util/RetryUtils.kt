package com.treasure.treasurebackend.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Executes a suspending [block] with non-blocking exponential backoff retries
 * for transient failures matched by [shouldRetry].
 *
 * Always rethrows [CancellationException] immediately to preserve structured concurrency.
 */
suspend fun <T> retryTransient(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 2000L,
    multiplier: Double = 2.0,
    shouldRetry: (Throwable) -> Boolean,
    block: suspend () -> T
): T {
    require(maxAttempts >= 1) { "maxAttempts must be at least 1" }

    var currentDelayMs = initialDelayMs
    var attempt = 1

    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (attempt >= maxAttempts || !shouldRetry(e)) {
                throw e
            }
            delay(currentDelayMs)
            currentDelayMs = (currentDelayMs * multiplier).toLong()
            attempt++
        }
    }
}
