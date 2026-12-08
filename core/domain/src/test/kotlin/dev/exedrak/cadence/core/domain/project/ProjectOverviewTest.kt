package dev.exedrak.cadence.core.domain.project

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeOccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.testing.FakeProjectRepository
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.project
import dev.exedrak.cadence.core.domain.testing.task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ProjectOverviewTest {
    @Test
    fun `groups tasks by project in date and time order`() {
        val tasks =
            listOf(
                task(id = 1, projectId = 1, date = MONDAY.plusDays(2)),
                task(id = 2, projectId = 1, date = MONDAY, start = "15:00"),
                task(id = 3, projectId = 1, date = MONDAY, start = "08:00"),
                task(id = 4, projectId = 2),
                activity(id = 5),
            )

        val overviews = projectOverviews(listOf(project(1), project(2), project(3)), tasks, emptyMap())

        assertThat(overviews.map { o -> o.tasks.map { it.activity.id.value } })
            .containsExactly(listOf(3L, 2L, 1L), listOf(4L), emptyList<Long>())
            .inOrder()
    }

    @Test
    fun `progress counts done tasks and leaves skipped ones out`() {
        val tasks = (1L..4L).map { task(id = it, projectId = 1, date = MONDAY.plusDays(it)) }
        val statuses =
            mapOf(
                OccurrenceKey(tasks[0].id, MONDAY.plusDays(1)) to OccurrenceStatus.DONE,
                OccurrenceKey(tasks[1].id, MONDAY.plusDays(2)) to OccurrenceStatus.SKIPPED,
                // A status on another date belongs to no task.
                OccurrenceKey(tasks[2].id, MONDAY) to OccurrenceStatus.DONE,
            )

        val overview = projectOverviews(listOf(project(1)), tasks, statuses).single()

        assertThat(overview.done).isEqualTo(1)
        assertThat(overview.total).isEqualTo(3)
        assertThat(overview.progress).isWithin(0.001f).of(1f / 3)
    }

    @Test
    fun `a project without tasks has no progress`() {
        val overview = projectOverviews(listOf(project(1)), emptyList(), emptyMap()).single()

        assertThat(overview.progress).isEqualTo(0f)
    }

    @Test
    fun `tasks take their project's color`() {
        val tinted = withProjectColors(listOf(task(id = 1, projectId = 1), activity(id = 2)), listOf(project(1)))

        assertThat(tinted.map { it.color }).containsExactly(ActivityColor.ORANGE, ActivityColor.DEFAULT).inOrder()
    }

    @Test
    fun `a project is active on its first and last day only within its dates`() {
        val project = project(startDate = MONDAY, endDate = MONDAY.plusDays(2))

        assertThat(listOf(-1L, 0L, 2L, 3L).map { project.isActiveOn(MONDAY.plusDays(it)) })
            .containsExactly(false, true, true, false)
            .inOrder()
    }

    @Test
    fun `rejects a blank name and an end before the start`() {
        assertThrows<IllegalArgumentException> { ProjectDraft(" ", ActivityColor.RED, MONDAY, MONDAY) }
        assertThrows<IllegalArgumentException> { ProjectDraft("A", ActivityColor.RED, MONDAY, MONDAY.minusDays(1)) }
    }

    @Test
    fun `observes progress as task statuses change`() =
        runTest {
            val activities = FakeActivityRepository()
            val statuses = FakeOccurrenceStatusRepository()
            val projects = FakeProjectRepository(activities = activities)
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, MONDAY, MONDAY.plusDays(7)))
            val template = task(id = 1, projectId = launch.id.value, date = MONDAY.plusDays(3))
            val step =
                activities.create(
                    ActivityDraft(template.title, template.schedule, template.timeBox, projectId = launch.id),
                )
            val observe = ObserveProjects(projects, activities, statuses)

            assertThat(observe().first().single().done).isEqualTo(0)
            statuses.setStatus(OccurrenceKey(step.id, MONDAY.plusDays(3)), OccurrenceStatus.DONE)
            assertThat(observe().first().single().done).isEqualTo(1)

            projects.delete(launch.id)
            assertThat(observe().first()).isEmpty()
            assertThat(activities.stored.filter { it.projectId == ProjectId(launch.id.value) }).isEmpty()
        }
}
