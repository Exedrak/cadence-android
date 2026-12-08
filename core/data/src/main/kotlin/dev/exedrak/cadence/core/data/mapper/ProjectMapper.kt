package dev.exedrak.cadence.core.data.mapper

import dev.exedrak.cadence.core.data.local.ProjectEntity
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import java.time.LocalDate

internal fun ProjectEntity.toDomain(): Project =
    try {
        Project(
            id = ProjectId(id),
            name = name,
            color = ColorCodes.colorOf(color) ?: throw CorruptDataException("Project $id has unknown color '$color'"),
            startDate = LocalDate.ofEpochDay(startEpochDay),
            endDate = LocalDate.ofEpochDay(endEpochDay),
        )
    } catch (e: IllegalArgumentException) {
        throw CorruptDataException("Project $id has invalid stored data", e)
    }

internal fun ProjectDraft.toEntity(): ProjectEntity =
    ProjectEntity(
        name = name,
        color = ColorCodes.codeOf(color),
        startEpochDay = startDate.toEpochDay(),
        endEpochDay = endDate.toEpochDay(),
    )

internal fun Project.toEntity(): ProjectEntity =
    ProjectEntity(
        id = id.value,
        name = name,
        color = ColorCodes.codeOf(color),
        startEpochDay = startDate.toEpochDay(),
        endEpochDay = endDate.toEpochDay(),
    )
