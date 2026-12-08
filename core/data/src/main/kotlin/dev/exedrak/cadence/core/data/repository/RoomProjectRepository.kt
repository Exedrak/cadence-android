package dev.exedrak.cadence.core.data.repository

import dev.exedrak.cadence.core.data.local.ProjectDao
import dev.exedrak.cadence.core.data.mapper.toDomain
import dev.exedrak.cadence.core.data.mapper.toEntity
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class RoomProjectRepository
    @Inject
    constructor(
        private val dao: ProjectDao,
    ) : ProjectRepository {
        override fun observeAll(): Flow<List<Project>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

        override suspend fun get(id: ProjectId): Project? = dao.get(id.value)?.toDomain()

        override suspend fun create(draft: ProjectDraft): Project =
            draft.withId(ProjectId(dao.insert(draft.toEntity())))

        override suspend fun update(project: Project): Boolean = dao.update(project.toEntity()) > 0

        override suspend fun delete(id: ProjectId): Boolean = dao.delete(id.value) > 0
    }
