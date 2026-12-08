package dev.exedrak.cadence.core.domain.update

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** Where releases are published. */
public fun interface UpdateSource {
    /**
     * The newest published release that has an APK, or `null` when there is none.
     *
     * @throws Exception when the source can't be reached or answers with something unreadable.
     */
    public suspend fun latest(): AvailableUpdate?
}

/** What the app remembers about update checks, on this device only. */
public interface UpdateSettings {
    /** Whether the app looks for updates by itself. On by default. */
    public val autoCheck: Flow<Boolean>

    public suspend fun setAutoCheck(enabled: Boolean)

    /** When the last successful check happened. */
    public suspend fun lastCheckedAt(): Instant?

    public suspend fun setLastCheckedAt(at: Instant)

    /** The update found by the last check, kept so it can still be offered without the network. */
    public val knownUpdate: Flow<AvailableUpdate?>

    public suspend fun setKnownUpdate(update: AvailableUpdate?)

    /** The version whose banner the user closed; it stays reachable from the settings. */
    public val dismissedVersion: Flow<AppVersion?>

    public suspend fun setDismissedVersion(version: AppVersion?)
}
