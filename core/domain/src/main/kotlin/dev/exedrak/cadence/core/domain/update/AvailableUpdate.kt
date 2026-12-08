package dev.exedrak.cadence.core.domain.update

/** A published release that can be downloaded and installed. */
public data class AvailableUpdate(
    val version: AppVersion,
    /** HTTPS address of the APK. */
    val downloadUrl: String,
    val sizeBytes: Long,
    /** Lowercase hex SHA-256 of the APK when the release publishes one; the download is checked against it. */
    val sha256: String?,
    /** Release notes, as written in the changelog. */
    val notes: String,
) {
    init {
        require(downloadUrl.startsWith("https://")) { "Updates are only downloaded over HTTPS: $downloadUrl" }
        require(sizeBytes > 0) { "An APK can't be empty" }
    }
}
