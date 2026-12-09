package dev.exedrak.cadence.core.domain.repository

/** Writes everything Cadence stores to a portable document, and restores it. */
public interface BackupRepository {
    /** All activities, projects and occurrence statuses as a backup document (JSON). */
    public suspend fun export(): String

    /**
     * Replaces everything stored with the contents of [document] in one transaction. If the document cannot be
     * restored, nothing changes.
     */
    public suspend fun restore(document: String): RestoreResult
}

/** The outcome of [BackupRepository.restore]. */
public sealed interface RestoreResult {
    public data class Restored(
        val activities: Int,
        val projects: Int,
    ) : RestoreResult

    /** Not a Cadence backup, or a damaged one. */
    public data object Invalid : RestoreResult

    /** Made by a newer version of Cadence, whose format this one does not know. */
    public data object NewerVersion : RestoreResult
}
