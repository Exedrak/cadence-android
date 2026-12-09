package dev.exedrak.cadence.core.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.data.repository.RoomActivityRepository
import dev.exedrak.cadence.core.data.repository.RoomOccurrenceStatusRepository
import dev.exedrak.cadence.core.data.repository.RoomProjectRepository
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.repository.RestoreResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class RoomBackupRepositoryTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC)
    private val start = LocalDate.of(2026, 12, 7)
    private val databases = mutableListOf<CadenceDatabase>()

    private class Store(
        database: CadenceDatabase,
        clock: Clock,
    ) {
        val backup = RoomBackupRepository(database, clock)
        val activities = RoomActivityRepository(database.activityDao())
        val projects = RoomProjectRepository(database.projectDao())
        val statuses = RoomOccurrenceStatusRepository(database.occurrenceStatusDao())
    }

    private lateinit var source: Store
    private lateinit var target: Store

    private fun newStore(): Store {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java).build()
        databases += database
        return Store(database, clock)
    }

    @Before
    fun setUp() {
        source = newStore()
        target = newStore()
    }

    @After
    fun tearDown() {
        databases.forEach { it.close() }
    }

    private suspend fun Store.fill() {
        val project = projects.create(ProjectDraft("Launch", ActivityColor.RED, start, start.plusDays(3)))
        val workout =
            activities.create(
                ActivityDraft(
                    "Workout",
                    Schedule(
                        RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
                        start,
                        start.plusDays(60),
                    ),
                    TimeBox(LocalTime.of(7, 30), Duration.ofMinutes(45)),
                    reminders = setOf(ReminderOffset.AT_START, ReminderOffset.minutesBefore(10)),
                    color = ActivityColor.ORANGE,
                ),
            )
        activities.create(
            ActivityDraft(
                "Ship it",
                Schedule(RecurrenceRule.Once, start.plusDays(2), start.plusDays(2)),
                TimeBox(LocalTime.of(10, 0), Duration.ofMinutes(90)),
                projectId = project.id,
            ),
        )
        activities.create(
            ActivityDraft(
                "Water plants",
                Schedule(RecurrenceRule.EveryNDays(3), start),
                TimeBox(LocalTime.of(18, 0), Duration.ofMinutes(15)),
            ),
        )
        statuses.setStatus(OccurrenceKey(workout.id, start), OccurrenceStatus.DONE)
        statuses.setStatus(OccurrenceKey(workout.id, start.plusDays(4)), OccurrenceStatus.SKIPPED)
    }

    @Test
    fun `a backup restores everything into another database`() =
        runTest {
            source.fill()

            val result = target.backup.restore(source.backup.export())

            assertThat(result).isEqualTo(RestoreResult.Restored(activities = 3, projects = 1))
            assertThat(target.activities.observeAll().first()).isEqualTo(source.activities.observeAll().first())
            assertThat(target.projects.observeAll().first()).isEqualTo(source.projects.observeAll().first())
            val range = start.minusDays(1) to start.plusDays(10)
            assertThat(target.statuses.observeBetween(range.first, range.second).first())
                .isEqualTo(source.statuses.observeBetween(range.first, range.second).first())
            // Restoring the restored data gives the same document.
            assertThat(target.backup.export()).isEqualTo(source.backup.export())
        }

    @Test
    fun `restoring replaces what was there`() =
        runTest {
            target.activities.create(
                ActivityDraft(
                    "Old",
                    Schedule(RecurrenceRule.Daily, start),
                    TimeBox(LocalTime.NOON, Duration.ofHours(1)),
                ),
            )
            source.fill()

            target.backup.restore(source.backup.export())

            assertThat(
                target.activities
                    .observeAll()
                    .first()
                    .map { it.title },
            ).containsExactly("Ship it", "Water plants", "Workout")
        }

    @Test
    fun `a file that is not a backup changes nothing`() =
        runTest {
            target.fill()
            val before = target.backup.export()

            assertThat(target.backup.restore("not json")).isEqualTo(RestoreResult.Invalid)
            assertThat(target.backup.restore("""{"format":"other","version":1}""")).isEqualTo(RestoreResult.Invalid)
            assertThat(target.backup.export()).isEqualTo(before)
        }

    @Test
    fun `a damaged backup changes nothing`() =
        runTest {
            source.fill()
            target.fill()
            val before = target.backup.export()
            // A task pointing at a project that is not in the file.
            val damaged = source.backup.export().replace("\"projectId\": 1", "\"projectId\": 99")

            assertThat(target.backup.restore(damaged)).isEqualTo(RestoreResult.Invalid)
            assertThat(target.backup.export()).isEqualTo(before)
        }

    @Test
    fun `a backup from a newer version is refused`() =
        runTest {
            val newer = """{"format":"cadence-backup","version":99,"exportedAt":"2030-01-01T00:00:00Z"}"""

            assertThat(target.backup.restore(newer)).isEqualTo(RestoreResult.NewerVersion)
        }
}
