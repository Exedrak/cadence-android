package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ProjectRepository] for tests in other modules.
 *
 * Pass [activities] to have [delete] remove the project's tasks too, as the database does.
 * Set [failure] to make every write throw it.
 */
public class FakeProjectRepository(
    initial: List<Project> = emptyList(),
    private val activities: FakeActivityRepository? = null,
) : ProjectRepository {
    private val projects = MutableStateFlow(initial.associateBy { it.id })
    private var nextId = (initial.maxOfOrNull { it.id.value } ?: 0) + 1

    public var failure: Throwable? = null

    /** Snapshot of the stored projects, for assertions. */
    public val stored: List<Project> get() = projects.value.values.sortedBy { it.id.value }

    override fun observeAll(): Flow<List<Project>> =
        projects.map { byId -> byId.values.sortedWith(compareBy({ it.startDate }, { it.name })) }

    override suspend fun get(id: ProjectId): Project? = projects.value[id]

    override suspend fun create(draft: ProjectDraft): Project {
        failure?.let { throw it }
        val created = draft.withId(ProjectId(nextId++))
        projects.update { it + (created.id to created) }
        return created
    }

    override suspend fun update(project: Project): Boolean {
        failure?.let { throw it }
        if (project.id !in projects.value) return false
        projects.update { it + (project.id to project) }
        return true
    }

    override suspend fun delete(id: ProjectId): Boolean {
        failure?.let { throw it }
        if (id !in projects.value) return false
        projects.update { it - id }
        activities?.stored?.filter { it.projectId == id }?.forEach { activities.delete(it.id) }
        return true
    }
}
