package dev.exedrak.cadence.core.update

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.sampleUpdate
import dev.exedrak.cadence.core.domain.update.AppVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class SharedPreferencesUpdateSettingsTest {
    private val settings = SharedPreferencesUpdateSettings(ApplicationProvider.getApplicationContext())

    @Test
    fun `defaults allow automatic checks and remember nothing`() =
        runTest {
            assertThat(settings.autoCheck.first()).isTrue()
            assertThat(settings.knownUpdate.first()).isNull()
            assertThat(settings.dismissedVersion.first()).isNull()
            assertThat(settings.lastCheckedAt()).isNull()
        }

    @Test
    fun `every value survives a round trip`() =
        runTest {
            val update = sampleUpdate("0.3.0").copy(sha256 = "ab".repeat(32))

            settings.setAutoCheck(false)
            settings.setKnownUpdate(update)
            settings.setDismissedVersion(AppVersion(0, 3, 0))
            settings.setLastCheckedAt(Instant.parse("2026-12-08T12:00:00Z"))

            assertThat(settings.autoCheck.first()).isFalse()
            assertThat(settings.knownUpdate.first()).isEqualTo(update)
            assertThat(settings.dismissedVersion.first()).isEqualTo(AppVersion(0, 3, 0))
            assertThat(settings.lastCheckedAt()).isEqualTo(Instant.parse("2026-12-08T12:00:00Z"))

            settings.setKnownUpdate(null)
            assertThat(settings.knownUpdate.first()).isNull()
        }
}
