package dev.exedrak.cadence.core.domain.agenda

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.testing.BOGOTA
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeOccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.testing.FakeProjectRepository
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ObserveAgendaTest {
    private val activities = FakeActivityRepository()
    private val statuses = FakeOccurrenceStatusRepository()
    private val projects = FakeProjectRepository()
    private val observeAgenda = ObserveAgenda(activities, statuses, projects)

    @Test
    fun `combines activities and statuses for the range`() =
        runTest {
            val template = activity(start = "07:00")
            val workout = activities.create(ActivityDraft(template.title, template.schedule, template.timeBox))
            statuses.setStatus(OccurrenceKey(workout.id, MONDAY), OccurrenceStatus.DONE)

            val agenda = observeAgenda(MONDAY, MONDAY.plusDays(1), BOGOTA).first()

            assertThat(agenda.entries.map { it.occurrence.date to it.status })
                .containsExactly(MONDAY to OccurrenceStatus.DONE, MONDAY.plusDays(1) to OccurrenceStatus.PENDING)
                .inOrder()
        }

    @Test
    fun `a status on the previous day reaches a block that runs past midnight`() =
        runTest {
            val template = activity(start = "23:00", minutes = 120)
            val nightShift = activities.create(ActivityDraft(template.title, template.schedule, template.timeBox))
            statuses.setStatus(OccurrenceKey(nightShift.id, MONDAY), OccurrenceStatus.SKIPPED)

            val firstEntry = observeAgenda(MONDAY.plusDays(1), MONDAY.plusDays(1), BOGOTA).first().entries.first()

            assertThat(firstEntry.occurrence.date).isEqualTo(MONDAY)
            assertThat(firstEntry.status).isEqualTo(OccurrenceStatus.SKIPPED)
        }

    @Test
    fun `lists the projects that overlap the range and draws their tasks in the project color`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, MONDAY, MONDAY.plusDays(2)))
            projects.create(ProjectDraft("Later", ActivityColor.BLUE, MONDAY.plusDays(5), MONDAY.plusDays(9)))
            val template = task(id = 1, projectId = launch.id.value)
            activities.create(
                ActivityDraft(
                    template.title,
                    template.schedule,
                    template.timeBox,
                    color = ActivityColor.GREEN,
                    projectId = launch.id,
                ),
            )

            val agenda = observeAgenda(MONDAY, MONDAY.plusDays(1), BOGOTA).first()

            assertThat(agenda.projects.map { it.name }).containsExactly("Launch")
            assertThat(
                agenda.entries
                    .single()
                    .activity.color,
            ).isEqualTo(ActivityColor.RED)
        }
}
