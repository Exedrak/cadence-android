package dev.exedrak.cadence.core.domain.model

import java.time.LocalDate

/** Stable identifier of a [Project], assigned by the repository when it is created. */
@JvmInline
public value class ProjectId(
    public val value: Long,
)

/**
 * Larger work that spans several days, from [startDate] to [endDate] inclusive, broken into one-off tasks.
 *
 * Its tasks are activities whose `projectId` points here. They are drawn in the project's [color], and the project
 * itself shows as an all-day bar across its dates.
 */
public data class Project(
    val id: ProjectId,
    val name: String,
    val color: ActivityColor,
    val startDate: LocalDate,
    val endDate: LocalDate,
) {
    init {
        requireValidProject(name, startDate, endDate)
    }

    /** True when [date] falls within the project's dates. */
    public fun isActiveOn(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)

    public companion object {
        public const val MAX_NAME_LENGTH: Int = 80
    }
}

/** A project that has not been saved yet, so it has no [ProjectId]. Same invariants as [Project]. */
public data class ProjectDraft(
    val name: String,
    val color: ActivityColor,
    val startDate: LocalDate,
    val endDate: LocalDate,
) {
    init {
        requireValidProject(name, startDate, endDate)
    }

    /** The saved project this draft becomes once the repository assigns [id]. */
    public fun withId(id: ProjectId): Project = Project(id, name, color, startDate, endDate)
}

private fun requireValidProject(
    name: String,
    startDate: LocalDate,
    endDate: LocalDate,
) {
    require(name.isNotBlank()) { "Project name must not be blank" }
    require(name.length <= Project.MAX_NAME_LENGTH) {
        "Project name must be at most ${Project.MAX_NAME_LENGTH} characters"
    }
    require(!endDate.isBefore(startDate)) { "End date ($endDate) must not be before start date ($startDate)" }
}
