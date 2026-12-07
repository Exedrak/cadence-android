package dev.exedrak.cadence.core.scheduling.receiver

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

private const val TAG = "CadenceReceiver"

/**
 * Runs [block] off the main thread while keeping the broadcast alive, then finishes it.
 *
 * A receiver has about ten seconds in total, so the work is cut short before that. Failures are logged rather
 * than thrown: a crash here would only lose the reminder, and the next trigger recomputes everything anyway.
 */
internal fun BroadcastReceiver.launchAsync(
    scope: CoroutineScope,
    block: suspend () -> Unit,
) {
    val pending = goAsync()
    scope.launch {
        try {
            withTimeout(TIMEOUT) { block() }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Broadcast work timed out", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Broadcast work failed", e)
        } finally {
            pending.finish()
        }
    }
}

private val TIMEOUT = 8.seconds
