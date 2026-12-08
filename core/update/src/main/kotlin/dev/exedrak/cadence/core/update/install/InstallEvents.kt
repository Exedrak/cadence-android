package dev.exedrak.cadence.core.update.install

import android.content.Intent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** What the system installer reported about a session. */
internal sealed interface InstallEvent {
    /** The system wants the user to confirm; the app must show [confirmation]. */
    data class NeedsConfirmation(
        val confirmation: Intent,
    ) : InstallEvent

    /** The user declined or closed the system prompt. */
    data object Cancelled : InstallEvent

    data class Failed(
        val message: String?,
    ) : InstallEvent
}

/** Carries installer results from [InstallResultReceiver] to the [dev.exedrak.cadence.core.update.UpdateManager]. */
@Singleton
internal class InstallEvents
    @Inject
    constructor() {
        private val events =
            MutableSharedFlow<InstallEvent>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        val flow: SharedFlow<InstallEvent> get() = events

        fun report(event: InstallEvent) {
            events.tryEmit(event)
        }
    }
