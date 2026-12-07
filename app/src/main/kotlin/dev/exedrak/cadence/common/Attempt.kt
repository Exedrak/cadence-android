package dev.exedrak.cadence.common

import kotlinx.coroutines.CancellationException

/** Like [runCatching], but never swallows coroutine cancellation. */
@Suppress("TooGenericExceptionCaught") // Storage can fail in many ways; every failure is reported to the user.
inline fun <T> attempt(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
