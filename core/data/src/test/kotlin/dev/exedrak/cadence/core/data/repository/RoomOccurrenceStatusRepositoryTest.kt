package dev.exedrak.cadence.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class RoomOccurrenceStatusRepositoryTest {
    private val monday = LocalDate.of(2026, 12, 7)

    private lateinit var database: CadenceDatabase
    private lateinit var activities: RoomActivityRepository
    private lateinit var statuses: RoomOccurrenceStatusRepository
    private var activityId = ActivityId(0)

    @Before
    fun setUp() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Context>()
            database = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java).build()
            activities = RoomActivityRepository(database.activityDao())
            statuses = RoomOccurrenceStatusRepository(database.occurrenceStatusDao())
            activityId =
                activities
                    .create(
                        ActivityDraft(
                            title = "Workout",
                            schedule = Schedule(RecurrenceRule.Daily, monday),
                            timeBox = TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
                        ),
                    ).id
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `stored statuses are returned for dates inside the range only`() =
        runTest {
            statuses.setStatus(OccurrenceKey(activityId, monday), OccurrenceStatus.DONE)
            statuses.setStatus(OccurrenceKey(activityId, monday.plusDays(5)), OccurrenceStatus.SKIPPED)

            val week = statuses.observeBetween(monday, monday.plusDays(1)).first()

            assertThat(week).containsExactly(OccurrenceKey(activityId, monday), OccurrenceStatus.DONE)
        }

    @Test
    fun `changing a status replaces it and pending removes it`() =
        runTest {
            val key = OccurrenceKey(activityId, monday)

            statuses.setStatus(key, OccurrenceStatus.DONE)
            statuses.setStatus(key, OccurrenceStatus.SKIPPED)
            assertThat(statuses.observeBetween(monday, monday).first()).containsExactly(key, OccurrenceStatus.SKIPPED)

            statuses.setStatus(key, OccurrenceStatus.PENDING)
            assertThat(statuses.observeBetween(monday, monday).first()).isEmpty()
        }

    @Test
    fun `deleting an activity deletes its statuses`() =
        runTest {
            statuses.setStatus(OccurrenceKey(activityId, monday), OccurrenceStatus.DONE)

            activities.delete(activityId)

            assertThat(statuses.observeBetween(monday, monday).first()).isEmpty()
        }
}
