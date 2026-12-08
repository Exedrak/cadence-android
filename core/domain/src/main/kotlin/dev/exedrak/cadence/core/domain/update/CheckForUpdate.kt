package dev.exedrak.cadence.core.domain.update

import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Provider

public sealed interface UpdateCheckResult {
    /** The check ran and the installed version is the newest. */
    public data object UpToDate : UpdateCheckResult

    public data class Available(
        val update: AvailableUpdate,
    ) : UpdateCheckResult

    /** An automatic check that didn't run: it is turned off or ran less than a day ago. */
    public data object NotChecked : UpdateCheckResult
}

/**
 * Asks the [UpdateSource] whether a version newer than the installed one exists, and remembers the answer.
 *
 * Automatic checks happen at most once every [AUTOMATIC_INTERVAL] and only while the user allows them. A check the
 * user asks for always runs.
 */
public class CheckForUpdate
    @Inject
    constructor(
        private val source: UpdateSource,
        private val settings: UpdateSettings,
        private val clock: Provider<Clock>,
    ) {
        /** The check made when the app opens. Errors propagate; callers decide whether to stay quiet. */
        public suspend fun automatic(installed: AppVersion): UpdateCheckResult {
            if (!settings.autoCheck.first()) return UpdateCheckResult.NotChecked
            val now = clock.get().instant()
            val last = settings.lastCheckedAt()
            // A clock that moved backwards must not postpone checks for days.
            val recent = last != null && !now.isBefore(last) && Duration.between(last, now) < AUTOMATIC_INTERVAL
            return if (recent) UpdateCheckResult.NotChecked else now(installed)
        }

        /** A check the user asked for. */
        public suspend fun now(installed: AppVersion): UpdateCheckResult {
            val newer = source.latest()?.takeIf { it.version > installed }
            settings.setKnownUpdate(newer)
            settings.setLastCheckedAt(clock.get().instant())
            return if (newer == null) UpdateCheckResult.UpToDate else UpdateCheckResult.Available(newer)
        }

        public companion object {
            public val AUTOMATIC_INTERVAL: Duration = Duration.ofHours(24)
        }
    }

/** This update if it is newer than [installed]; a remembered update is stale once it has been installed. */
public fun AvailableUpdate?.newerThan(installed: AppVersion): AvailableUpdate? = this?.takeIf { it.version > installed }
