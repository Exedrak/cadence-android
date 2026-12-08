package dev.exedrak.cadence.core.update

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.update.AppVersion
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertThrows
import org.junit.Test

class GitHubReleaseTest {
    private val apk =
        """
        {"name": "app-release.apk", "size": 2115500, "state": "uploaded",
         "content_type": "application/vnd.android.package-archive",
         "digest": "sha256:F10BDE83D2C03A59C1385430E357042DAFF6C05DA05B833CC6866DF08CC65337",
         "browser_download_url": "https://github.com/Exedrak/cadence-android/releases/download/v0.3.0/app-release.apk"}
        """
    private val aab =
        """
        {"name": "app-release.aab", "size": 5093121, "state": "uploaded",
         "browser_download_url": "https://github.com/Exedrak/cadence-android/releases/download/v0.3.0/app-release.aab"}
        """

    private fun release(
        tag: String = "v0.3.0",
        assets: String = "$aab, $apk",
        extra: String = "",
    ) = """{"tag_name": "$tag", "body": "\n### Added\n- Updates\n", "assets": [$assets], "id": 1 $extra}"""

    @Test
    fun `the APK of a published release becomes an update`() {
        val update = requireNotNull(parseLatestRelease(release()))

        assertThat(update.version).isEqualTo(AppVersion(0, 3, 0))
        assertThat(update.downloadUrl).endsWith("/v0.3.0/app-release.apk")
        assertThat(update.sizeBytes).isEqualTo(2_115_500)
        assertThat(update.sha256).isEqualTo("f10bde83d2c03a59c1385430e357042daff6c05da05b833cc6866df08cc65337")
        assertThat(update.notes).isEqualTo("### Added\n- Updates")
    }

    @Test
    fun `releases that can't be installed are ignored`() {
        assertThat(parseLatestRelease(release(assets = aab))).isNull()
        assertThat(parseLatestRelease(release(tag = "nightly"))).isNull()
        assertThat(parseLatestRelease(release(extra = """, "prerelease": true"""))).isNull()
        assertThat(parseLatestRelease(release(extra = """, "draft": true"""))).isNull()
        assertThat(parseLatestRelease(release(assets = apk.replace("\"uploaded\"", "\"starter\"")))).isNull()
        assertThat(parseLatestRelease(release(assets = apk.replace("https://", "http://")))).isNull()
    }

    @Test
    fun `a missing or unknown digest leaves the checksum out`() {
        val noDigest = apk.replace(Regex(""""digest": "[^"]+","""), "")

        assertThat(parseLatestRelease(release(assets = noDigest))?.sha256).isNull()
        assertThat(parseLatestRelease(release(assets = apk.replace("sha256:", "md5:")))?.sha256).isNull()
    }

    @Test
    fun `an answer that isn't a release is an error`() {
        assertThrows(SerializationException::class.java) { parseLatestRelease("""{"message": "Not Found"}""") }
    }
}
