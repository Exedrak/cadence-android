package dev.exedrak.cadence.core.update

import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The part of GitHub's "latest release" answer the app needs. */
@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
internal data class GitHubAsset(
    val name: String,
    val size: Long,
    @SerialName("browser_download_url") val downloadUrl: String,
    val state: String = "uploaded",
    val digest: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

private val sha256Digest = Regex("sha256:([0-9a-fA-F]{64})")

/**
 * The update described by a GitHub release, or `null` when the release can't be installed: a draft or pre-release,
 * a tag that isn't a version, or no finished APK over HTTPS.
 *
 * @throws kotlinx.serialization.SerializationException when [body] is not a release.
 */
internal fun parseLatestRelease(body: String): AvailableUpdate? {
    val release = json.decodeFromString<GitHubRelease>(body)
    if (release.draft || release.prerelease) return null
    val version = AppVersion.parse(release.tagName) ?: return null
    val apk =
        release.assets.firstOrNull {
            it.name.endsWith(".apk") && it.state == "uploaded" && it.size > 0 && it.downloadUrl.startsWith("https://")
        } ?: return null
    return AvailableUpdate(
        version = version,
        downloadUrl = apk.downloadUrl,
        sizeBytes = apk.size,
        sha256 =
            apk.digest
                ?.let { sha256Digest.matchEntire(it) }
                ?.groupValues
                ?.get(1)
                ?.lowercase(),
        notes = release.body.orEmpty().trim(),
    )
}
