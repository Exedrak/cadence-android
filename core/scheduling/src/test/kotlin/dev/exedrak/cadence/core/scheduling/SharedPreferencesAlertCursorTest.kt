package dev.exedrak.cadence.core.scheduling

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class SharedPreferencesAlertCursorTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `starts empty and survives a new instance`() =
        runTest {
            assertThat(SharedPreferencesAlertCursor(context).lastCheckedAt()).isNull()

            val at = Instant.parse("2026-12-07T14:00:00.123Z")
            SharedPreferencesAlertCursor(context).setLastCheckedAt(at)

            assertThat(SharedPreferencesAlertCursor(context).lastCheckedAt()).isEqualTo(at)
        }
}
