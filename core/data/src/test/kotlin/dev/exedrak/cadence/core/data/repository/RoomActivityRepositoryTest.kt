package dev.exedrak.cadence.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek.TUESDAY
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class RoomActivityRepositoryTest {
    private lateinit var database: CadenceDatabase
    private lateinit var repository: RoomActivityRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java).build()
        repository = RoomActivityRepository(database.activityDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `create assigns an id and the activity can be read back`() =
        runTest {
            val created = repository.create(draft("Workout"))

            assertThat(created.id.value).isGreaterThan(0L)
            assertThat(repository.get(created.id)).isEqualTo(created)
        }

    @Test
    fun `get returns null for an unknown id`() =
        runTest {
            assertThat(repository.get(ActivityId(404))).isNull()
        }

    @Test
    fun `observeAll emits activities sorted by title, case-insensitively, and reacts to changes`() =
        runTest {
            repository.observeAll().test {
                assertThat(awaitItem()).isEmpty()

                repository.create(draft("reading"))
                assertThat(awaitItem().map { it.title }).containsExactly("reading")

                repository.create(draft("Exercise"))
                assertThat(awaitItem().map { it.title }).containsExactly("Exercise", "reading").inOrder()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `update replaces every field, reminders included`() =
        runTest {
            val created = repository.create(draft("Workout", reminders = setOf(ReminderOffset.AT_START)))
            val edited =
                created.copy(
                    title = "Evening workout",
                    schedule = Schedule(RecurrenceRule.Weekly(setOf(TUESDAY)), LocalDate.of(2026, 12, 8)),
                    timeBox = TimeBox(LocalTime.of(18, 0), Duration.ofMinutes(30)),
                    reminders = setOf(ReminderOffset.minutesBefore(15), ReminderOffset.minutesBefore(5)),
                )

            assertThat(repository.update(edited)).isTrue()
            assertThat(repository.get(created.id)).isEqualTo(edited)
        }

    @Test
    fun `update reports a missing activity instead of creating it`() =
        runTest {
            val ghost = draft("Ghost").withId(ActivityId(404))

            assertThat(repository.update(ghost)).isFalse()
            assertThat(repository.get(ghost.id)).isNull()
        }

    @Test
    fun `delete removes the activity and cascades to its reminders`() =
        runTest {
            val created = repository.create(draft("Workout", reminders = setOf(ReminderOffset.AT_START)))

            assertThat(repository.delete(created.id)).isTrue()
            assertThat(repository.get(created.id)).isNull()
            assertThat(reminderRowCount()).isEqualTo(0)
            assertThat(repository.delete(created.id)).isFalse()
        }

    private fun reminderRowCount(): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM activity_reminders").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun draft(
        title: String,
        reminders: Set<ReminderOffset> = emptySet(),
    ) = ActivityDraft(
        title = title,
        schedule = Schedule(RecurrenceRule.EveryNDays(2), LocalDate.of(2026, 12, 7)),
        timeBox = TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
        reminders = reminders,
    )
}
