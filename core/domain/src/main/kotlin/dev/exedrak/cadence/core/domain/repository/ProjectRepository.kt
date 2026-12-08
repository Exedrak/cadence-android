package dev.exedrak.cadence.core.domain.repository

import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import kotlinx.coroutines.flow.Flow

/** Source of truth for projects. Their tasks are activities, stored by [ActivityRepository]. */
public interface ProjectRepository {
    /** All projects ordered by start date, then name, re-emitted whenever any of them changes. */
    public fun observeAll(): Flow<List<Project>>

    /** The project with [id], or `null` if it does not exist. */
    public suspend fun get(id: ProjectId): Project?

    /** Saves [draft] and returns it with its newly assigned id. */
    public suspend fun create(draft: ProjectDraft): Project

    /** Replaces the stored project. Returns `false` if no project has that id. */
    public suspend fun update(project: Project): Boolean

    /** Deletes the project together with all its tasks. Returns `false` if no project has that id. */
    public suspend fun delete(id: ProjectId): Boolean
}
