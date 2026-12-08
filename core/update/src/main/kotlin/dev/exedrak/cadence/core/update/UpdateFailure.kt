package dev.exedrak.cadence.core.update

/** Why an update could not be installed, in terms the user can act on. */
public enum class UpdateFailure {
    /** The download failed or was interrupted: usually the network. */
    DOWNLOAD,

    /** The file doesn't match the published size or checksum. */
    CORRUPT,

    /** The file isn't a newer Cadence signed with the same key as the installed app. */
    NOT_TRUSTED,

    /** The system installer refused it. */
    INSTALL,
}

internal class UpdateException(
    val reason: UpdateFailure,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
