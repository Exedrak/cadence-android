package dev.exedrak.cadence.core.domain.update

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.FakeUpdateSettings
import dev.exedrak.cadence.core.domain.testing.FakeUpdateSource
import dev.exedrak.cadence.core.domain.testing.MutableClock
import dev.exedrak.cadence.core.domain.testing.sampleUpdate
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class CheckForUpdateTest {
    private val installed = AppVersion(0, 2, 0)
    private val source = FakeUpdateSource()
    private val settings = FakeUpdateSettings()
    private val clock = MutableClock(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)
    private val check = CheckForUpdate(source, settings, { clock })

    @Test
    fun `a newer release is offered and remembered`() =
        runTest {
            source.latest = sampleUpdate("0.3.0")

            val result = check.automatic(installed)

            assertThat(result).isEqualTo(UpdateCheckResult.Available(sampleUpdate("0.3.0")))
            assertThat(settings.knownUpdate.value).isEqualTo(sampleUpdate("0.3.0"))
            assertThat(settings.lastChecked).isEqualTo(clock.instant())
        }

    @Test
    fun `the same or an older release means up to date and clears a stale offer`() =
        runTest {
            settings.knownUpdate.value = sampleUpdate("0.3.0")
            source.latest = sampleUpdate("0.2.0")

            assertThat(check.now(installed)).isEqualTo(UpdateCheckResult.UpToDate)
            assertThat(settings.knownUpdate.value).isNull()

            source.latest = null
            assertThat(check.now(installed)).isEqualTo(UpdateCheckResult.UpToDate)
        }

    @Test
    fun `automatic checks run at most once a day`() =
        runTest {
            check.automatic(installed)
            clock.now = clock.now.plus(Duration.ofHours(23))
            assertThat(check.automatic(installed)).isEqualTo(UpdateCheckResult.NotChecked)

            clock.now = clock.now.plus(Duration.ofHours(1))
            assertThat(check.automatic(installed)).isEqualTo(UpdateCheckResult.UpToDate)
            assertThat(source.calls).isEqualTo(2)
        }

    @Test
    fun `a clock moved backwards does not postpone the next check`() =
        runTest {
            settings.lastChecked = clock.instant().plus(Duration.ofDays(3))

            assertThat(check.automatic(installed)).isEqualTo(UpdateCheckResult.UpToDate)
        }

    @Test
    fun `turning automatic checks off stops them but not a check the user asks for`() =
        runTest {
            settings.autoCheck.value = false

            assertThat(check.automatic(installed)).isEqualTo(UpdateCheckResult.NotChecked)
            assertThat(source.calls).isEqualTo(0)
            assertThat(check.now(installed)).isEqualTo(UpdateCheckResult.UpToDate)
        }

    @Test
    fun `a failed check keeps the previous state and is retried next time`() =
        runTest {
            settings.knownUpdate.value = sampleUpdate("0.3.0")
            source.failing = true

            assertThrows<IOException> { check.automatic(installed) }

            assertThat(settings.knownUpdate.value).isEqualTo(sampleUpdate("0.3.0"))
            assertThat(settings.lastChecked).isNull()
        }

    @Test
    fun `a remembered update stops being offered once it is installed`() {
        assertThat(sampleUpdate("0.3.0").newerThan(installed)).isNotNull()
        assertThat(sampleUpdate("0.3.0").newerThan(AppVersion(0, 3, 0))).isNull()
    }
}
