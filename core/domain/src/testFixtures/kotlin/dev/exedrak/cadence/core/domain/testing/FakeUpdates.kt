package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.domain.update.UpdateSettings
import dev.exedrak.cadence.core.domain.update.UpdateSource
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException
import java.time.Instant

/** Answers with [latest], or throws when [failing]; counts the calls. */
public class FakeUpdateSource(
    public var latest: AvailableUpdate? = null,
) : UpdateSource {
    public var failing: Boolean = false
    public var calls: Int = 0
        private set

    override suspend fun latest(): AvailableUpdate? {
        calls++
        if (failing) throw IOException("offline")
        return latest
    }
}

public class FakeUpdateSettings : UpdateSettings {
    override val autoCheck: MutableStateFlow<Boolean> = MutableStateFlow(true)
    override val knownUpdate: MutableStateFlow<AvailableUpdate?> = MutableStateFlow(null)
    override val dismissedVersion: MutableStateFlow<AppVersion?> = MutableStateFlow(null)
    public var lastChecked: Instant? = null

    override suspend fun setAutoCheck(enabled: Boolean) {
        autoCheck.value = enabled
    }

    override suspend fun lastCheckedAt(): Instant? = lastChecked

    override suspend fun setLastCheckedAt(at: Instant) {
        lastChecked = at
    }

    override suspend fun setKnownUpdate(update: AvailableUpdate?) {
        knownUpdate.value = update
    }

    override suspend fun setDismissedVersion(version: AppVersion?) {
        dismissedVersion.value = version
    }
}

/** A release of [version] with a plausible APK. */
public fun sampleUpdate(version: String): AvailableUpdate =
    AvailableUpdate(
        version = requireNotNull(AppVersion.parse(version)),
        downloadUrl = "https://example.com/cadence-$version.apk",
        sizeBytes = 2_000_000,
        sha256 = null,
        notes = "Release notes for $version",
    )
