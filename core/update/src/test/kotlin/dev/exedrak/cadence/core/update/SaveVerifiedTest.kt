package dev.exedrak.cadence.core.update

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.sampleUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class SaveVerifiedTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val bytes = ByteArray(200_000) { (it % 251).toByte() }
    private val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val update = sampleUpdate("0.3.0").copy(sizeBytes = bytes.size.toLong(), sha256 = sha256)
    private val target get() = File(folder.root, "cadence.apk")

    @Test
    fun `a matching download is saved and reports its progress`() =
        runTest {
            val progress = mutableListOf<Long>()

            saveVerified(bytes.inputStream(), target, update) { progress += it }

            assertThat(target.readBytes()).isEqualTo(bytes)
            assertThat(progress.last()).isEqualTo(bytes.size.toLong())
            assertThat(progress).isInOrder()
        }

    @Test
    fun `a wrong checksum, a short file or an oversized file is rejected and nothing is kept`() =
        runTest {
            val altered = bytes.copyOf().also { it[0] = 99 }
            assertCorrupt { saveVerified(altered.inputStream(), target, update) {} }
            assertCorrupt { saveVerified(bytes.copyOf(1_000).inputStream(), target, update) {} }
            assertCorrupt { saveVerified((bytes + bytes).inputStream(), target, update) {} }

            assertThat(folder.root.listFiles()).isEmpty()
        }

    @Test
    fun `without a published checksum the size still has to match`() =
        runTest {
            saveVerified(bytes.inputStream(), target, update.copy(sha256 = null)) {}

            assertThat(target.length()).isEqualTo(bytes.size.toLong())
        }

    private suspend fun assertCorrupt(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected the download to be rejected")
        } catch (e: UpdateException) {
            assertThat(e.reason).isEqualTo(UpdateFailure.CORRUPT)
        }
    }
}
