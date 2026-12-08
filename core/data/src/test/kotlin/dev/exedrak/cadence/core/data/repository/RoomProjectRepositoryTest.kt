package dev.exedrak.cadence.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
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
class RoomProjectRepositoryTest {
    private lateinit var database: CadenceDatabase
    private lateinit var projects: RoomProjectRepository
    private lateinit var activities: RoomActivityRepository
    private lateinit var statuses: RoomOccurrenceStatusRepository

    private val start = LocalDate.of(2026, 12, 7)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java).build()
        projects = RoomProjectRepository(database.projectDao())
        activities = RoomActivityRepository(database.activityDao())
        statuses = RoomOccurrenceStatusRepository(database.occurrenceStatusDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `projects are stored, updated and listed by start date`() =
        runTest {
            val later =
                projects.create(
                    ProjectDraft("Move", ActivityColor.BLUE, start.plusDays(10), start.plusDays(20)),
                )
            val sooner = projects.create(ProjectDraft("Launch", ActivityColor.RED, start, start.plusDays(3)))

            assertThat(projects.observeAll().first()).containsExactly(sooner, later).inOrder()

            val renamed = sooner.copy(name = "Launch v2", color = ActivityColor.GREEN)
            assertThat(projects.update(renamed)).isTrue()
            assertThat(projects.get(sooner.id)).isEqualTo(renamed)
        }

    @Test
    fun `a one-off task keeps its project and goes away with it, status included`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, start, start.plusDays(3)))
            val task =
                activities.create(
                    ActivityDraft(
                        title = "Write the post",
                        schedule = Schedule(RecurrenceRule.Once, start.plusDays(1)),
                        timeBox = TimeBox(LocalTime.of(10, 0), Duration.ofMinutes(90)),
                        color = ActivityColor.RED,
                        projectId = launch.id,
                    ),
                )
            statuses.setStatus(OccurrenceKey(task.id, start.plusDays(1)), OccurrenceStatus.DONE)

            assertThat(activities.get(task.id)).isEqualTo(task)

            assertThat(projects.delete(launch.id)).isTrue()
            assertThat(activities.get(task.id)).isNull()
            assertThat(statuses.observeBetween(start, start.plusDays(3)).first()).isEmpty()
            assertThat(projects.delete(launch.id)).isFalse()
        }
}
